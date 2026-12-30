package com.chesstrainer.app.engine

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import com.chesstrainer.app.R
import com.chesstrainer.app.data.user.CustomEngineEntity
import com.chesstrainer.app.ui.i18n.UiText
import java.io.File

class EngineRegistry(private val context: Context) {

    fun discoverEngines(customEngines: List<CustomEngineEntity> = emptyList()): List<EngineInfo> {
        val libDir = File(context.applicationInfo.nativeLibraryDir)
        val result = mutableListOf<EngineInfo>()
        val knownFiles = mutableSetOf("libtyagas.so", "libstockfish.so", "libweiss.so")

        // 1. Primary bundled engines
        val tyagasFile = File(libDir, "libtyagas.so")
        result.add(
            EngineInfo(
                id = DEFAULT_ENGINE_ID,
                displayName = "tyagas NNUE",
                fileName = "libtyagas.so",
                path = tyagasFile.absolutePath,
                isInstalled = tyagasFile.exists(),
                descriptionUiText = UiText.StringResource(R.string.engine_desc_tyagas),
                supportsEloLimit = true,
                supportsPlayStyle = true,
                minElo = 1000,
                maxElo = 3000,
                sourceType = EngineSourceType.BUNDLED,
            )
        )

        val stockfishFile = File(libDir, "libstockfish.so")
        if (stockfishFile.exists()) {
            result.add(
                EngineInfo(
                    id = "stockfish",
                    displayName = "Stockfish NNUE",
                    fileName = "libstockfish.so",
                    path = stockfishFile.absolutePath,
                    isInstalled = true,
                    descriptionUiText = UiText.StringResource(R.string.engine_desc_stockfish),
                    supportsEloLimit = true,
                    supportsPlayStyle = false,
                    minElo = 1320,
                    maxElo = 3190,
                    sourceType = EngineSourceType.BUNDLED,
                )
            )
        }

        val weissFile = File(libDir, "libweiss.so")
        if (weissFile.exists()) {
            result.add(
                EngineInfo(
                    id = "weiss",
                    displayName = "Weiss",
                    fileName = "libweiss.so",
                    path = weissFile.absolutePath,
                    isInstalled = true,
                    descriptionUiText = UiText.StringResource(R.string.engine_desc_weiss),
                    supportsEloLimit = false,
                    sourceType = EngineSourceType.BUNDLED,
                )
            )
        }

        // 2. Auto-discover any extra lib*.so dropped into jniLibs/arm64-v8a/ (excluding libandroidx.*)
        val extraBundled = libDir.listFiles()
            ?.filter { file ->
                file.isFile &&
                    file.name.startsWith("lib") &&
                    file.name.endsWith(".so") &&
                    !file.name.startsWith("libandroidx.") &&
                    file.name != "libc++_shared.so" &&
                    file.name !in knownFiles
            }
            ?.sortedBy { it.name }
            .orEmpty()
        for (file in extraBundled) {
            val rawId = file.name.removePrefix("lib").removeSuffix(".so")
                .removePrefix("uci_")
            val label = rawId.replace('_', ' ').replaceFirstChar { it.uppercaseChar() }
            result.add(
                EngineInfo(
                    id = "lib_$rawId",
                    displayName = label,
                    fileName = file.name,
                    path = file.absolutePath,
                    isInstalled = true,
                    descriptionUiText = UiText.StringResource(R.string.engine_desc_auto_discovered, file.name),
                    supportsEloLimit = false,
                    sourceType = EngineSourceType.BUNDLED,
                )
            )
        }

        // 3. Open Exchange (OEX) engine packages installed on device
        result.addAll(discoverOexEngines())

        // 4. User-added TCP UCI engines (e.g. Termux socat on 127.0.0.1:9000)
        for (custom in customEngines) {
            result.add(
                EngineInfo(
                    id = "tcp_${custom.id}",
                    displayName = custom.name,
                    fileName = "${custom.host}:${custom.port}",
                    path = "",
                    isInstalled = true,
                    descriptionUiText = UiText.StringResource(R.string.engine_desc_tcp, custom.host, custom.port),
                    supportsEloLimit = false,
                    sourceType = EngineSourceType.TCP,
                    tcpHost = custom.host,
                    tcpPort = custom.port,
                    customDbId = custom.id,
                )
            )
        }

        return result
    }

    private fun discoverOexEngines(): List<EngineInfo> {
        val found = mutableListOf<EngineInfo>()
        val seenPaths = mutableSetOf<String>()
        val pm = context.packageManager

        runCatching {
            val intent = Intent(OEX_ACTION)
            val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(
                    intent,
                    PackageManager.ResolveInfoFlags.of(PackageManager.GET_META_DATA.toLong()),
                )
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, PackageManager.GET_META_DATA)
            }

            for (ri in resolved) {
                val actInfo = ri.activityInfo ?: continue
                if (actInfo.packageName == context.packageName) continue
                val pkgAppInfo = actInfo.applicationInfo ?: continue
                val pkgLibDir = File(pkgAppInfo.nativeLibraryDir ?: continue)
                val appLabel = runCatching { pm.getApplicationLabel(pkgAppInfo).toString() }
                    .getOrDefault(actInfo.packageName)

                // Try OEX content provider authority metadata first
                val authority = actInfo.metaData?.getString("chess.provider.engine.authority")
                var addedFromProvider = false
                if (!authority.isNullOrBlank()) {
                    runCatching {
                        val uri = Uri.parse("content://$authority")
                        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                            val nameCol = cursor.getColumnIndex("name")
                            val fileCol = cursor.getColumnIndex("filename")
                            while (cursor.moveToNext()) {
                                val fileName = if (fileCol >= 0) cursor.getString(fileCol) else null
                                val engName = if (nameCol >= 0) cursor.getString(nameCol) else appLabel
                                if (!fileName.isNullOrBlank()) {
                                    val bin = File(pkgLibDir, fileName)
                                    if (bin.exists() && seenPaths.add(bin.absolutePath)) {
                                        found.add(
                                            EngineInfo(
                                                id = "oex_${actInfo.packageName}_${fileName.removeSuffix(".so")}",
                                                displayName = engName ?: appLabel,
                                                fileName = fileName,
                                                path = bin.absolutePath,
                                                isInstalled = true,
                                                descriptionUiText = UiText.StringResource(R.string.engine_desc_oex, appLabel),
                                                sourceType = EngineSourceType.OEX,
                                            )
                                        )
                                        addedFromProvider = true
                                    }
                                }
                            }
                        }
                    }
                }

                // Fallback: inspect package's nativeLibraryDir
                if (!addedFromProvider && pkgLibDir.exists() && pkgLibDir.isDirectory) {
                    val libs = pkgLibDir.listFiles()
                        ?.filter {
                            it.isFile &&
                                it.name.startsWith("lib") &&
                                it.name.endsWith(".so") &&
                                !it.name.startsWith("libandroidx.") &&
                                it.name != "libc++_shared.so"
                        }
                        .orEmpty()
                    for (bin in libs) {
                        if (seenPaths.add(bin.absolutePath)) {
                            val label = bin.name.removePrefix("lib").removeSuffix(".so")
                                .replaceFirstChar { it.uppercaseChar() }
                            found.add(
                                EngineInfo(
                                    id = "oex_${actInfo.packageName}_${bin.name.removeSuffix(".so")}",
                                    displayName = "$label ($appLabel)",
                                    fileName = bin.name,
                                    path = bin.absolutePath,
                                    isInstalled = true,
                                    descriptionUiText = UiText.StringResource(R.string.engine_desc_oex_pkg, actInfo.packageName),
                                    sourceType = EngineSourceType.OEX,
                                )
                            )
                        }
                    }
                }
            }
        }

        return found
    }

    companion object {
        const val OEX_ACTION = "intent.chess.provider.ENGINE"
        const val DEFAULT_ENGINE_ID = "tyagas"

        fun normalizeEngineId(id: String?): String =
            if (id.isNullOrBlank() || id == "chessbot") DEFAULT_ENGINE_ID else id
    }
}
