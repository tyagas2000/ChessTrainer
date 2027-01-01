package com.chesstrainer.app.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FlipCameraAndroid
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chesstrainer.app.R
import com.chesstrainer.app.chess.BoardEditorState
import com.chesstrainer.app.chess.EditorTool
import com.chesstrainer.app.chess.Piece
import com.chesstrainer.app.chess.PieceColor
import com.chesstrainer.app.chess.PieceType
import com.chesstrainer.app.chess.Squares
import com.chesstrainer.app.ui.components.drawChessPiece
import com.chesstrainer.app.ui.theme.BoardTheme
import com.chesstrainer.app.ui.theme.ChessGreen
import com.chesstrainer.app.ui.theme.CoralError

private val PALETTE_ORDER = listOf(
    PieceType.KING,
    PieceType.QUEEN,
    PieceType.ROOK,
    PieceType.BISHOP,
    PieceType.KNIGHT,
    PieceType.PAWN,
)

@Composable
fun BoardEditorScreen(
    initialFen: String? = null,
    boardTheme: BoardTheme = BoardTheme.CHESS_GREEN,
    onBack: () -> Unit,
    onPlayFromFen: (String) -> Unit,
    onAnalyzeFen: (String) -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    var editor by remember(initialFen) {
        val parsed = initialFen?.takeIf { it.isNotBlank() }?.let {
            BoardEditorState.fromFen(it).getOrNull()
        }
        mutableStateOf(parsed ?: BoardEditorState.startpos())
    }
    val currentFen = remember(editor) { editor.toFen() }
    var fenText by remember(currentFen) { mutableStateOf(currentFen) }
    var fenError by remember { mutableStateOf(false) }
    val validationErrors = remember(editor) { editor.validate() }
    val isValid = validationErrors.isEmpty()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.common_back),
                    )
                }
                Text(
                    text = stringResource(R.string.editor_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
            IconButton(onClick = { editor = editor.copy(flipped = !editor.flipped) }) {
                Icon(
                    imageVector = Icons.Default.FlipCameraAndroid,
                    contentDescription = stringResource(R.string.common_flip_board),
                )
            }
        }

        // Quick action buttons
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = {
                    editor = BoardEditorState.startpos().copy(
                        flipped = editor.flipped,
                        selectedTool = editor.selectedTool,
                    )
                    fenError = false
                },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.editor_start_pos), maxLines = 1, fontSize = 12.sp)
            }
            OutlinedButton(
                onClick = {
                    editor = BoardEditorState.empty().copy(
                        flipped = editor.flipped,
                        selectedTool = editor.selectedTool,
                    )
                    fenError = false
                },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.editor_clear_board), maxLines = 1, fontSize = 12.sp)
            }
            OutlinedButton(
                onClick = { editor = editor.copy(flipped = !editor.flipped) },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            ) {
                Icon(Icons.Default.FlipCameraAndroid, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.editor_flip), maxLines = 1, fontSize = 12.sp)
            }
        }

        // Interactive Editor Board
        EditorBoardCanvas(
            state = editor,
            boardTheme = boardTheme,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            onTapSquare = { sq ->
                editor = editor.tapSquare(sq)
                fenError = false
            },
        )

        // Piece Palette (White 6, Black 6 + Eraser)
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PALETTE_ORDER.forEach { pt ->
                        val piece = Piece(PieceColor.WHITE, pt)
                        PalettePieceCell(
                            piece = piece,
                            selected = editor.selectedTool == EditorTool.PlacePiece(piece),
                            onClick = { editor = editor.copy(selectedTool = EditorTool.PlacePiece(piece)) },
                        )
                    }
                    // Empty spacer cell for symmetric 7-column alignment
                    Box(modifier = Modifier.size(44.dp))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PALETTE_ORDER.forEach { pt ->
                        val piece = Piece(PieceColor.BLACK, pt)
                        PalettePieceCell(
                            piece = piece,
                            selected = editor.selectedTool == EditorTool.PlacePiece(piece),
                            onClick = { editor = editor.copy(selectedTool = EditorTool.PlacePiece(piece)) },
                        )
                    }
                    val eraserSelected = editor.selectedTool == EditorTool.Eraser
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (eraserSelected) ChessGreen.copy(alpha = 0.24f)
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                            .border(
                                width = if (eraserSelected) 2.dp else 1.dp,
                                color = if (eraserSelected) ChessGreen else MaterialTheme.colorScheme.outline,
                                shape = RoundedCornerShape(8.dp),
                            )
                            .clickable { editor = editor.copy(selectedTool = EditorTool.Eraser) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Backspace,
                            contentDescription = stringResource(R.string.editor_eraser),
                            tint = if (eraserSelected) ChessGreen else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }

        // Side to move & Castling rights
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.editor_side_to_move),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = editor.sideToMove == PieceColor.WHITE,
                        onClick = { editor = editor.copy(sideToMove = PieceColor.WHITE) },
                        label = { Text(stringResource(R.string.common_white)) },
                        modifier = Modifier.weight(1f),
                    )
                    FilterChip(
                        selected = editor.sideToMove == PieceColor.BLACK,
                        onClick = { editor = editor.copy(sideToMove = PieceColor.BLACK) },
                        label = { Text(stringResource(R.string.common_black)) },
                        modifier = Modifier.weight(1f),
                    )
                }

                Text(
                    text = stringResource(R.string.editor_castling_rights),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = editor.castleWK,
                        onClick = { editor = editor.copy(castleWK = !editor.castleWK) },
                        label = { Text("K") },
                        modifier = Modifier.weight(1f),
                    )
                    FilterChip(
                        selected = editor.castleWQ,
                        onClick = { editor = editor.copy(castleWQ = !editor.castleWQ) },
                        label = { Text("Q") },
                        modifier = Modifier.weight(1f),
                    )
                    FilterChip(
                        selected = editor.castleBK,
                        onClick = { editor = editor.copy(castleBK = !editor.castleBK) },
                        label = { Text("k") },
                        modifier = Modifier.weight(1f),
                    )
                    FilterChip(
                        selected = editor.castleBQ,
                        onClick = { editor = editor.copy(castleBQ = !editor.castleBQ) },
                        label = { Text("q") },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Live FEN field + Copy / Paste
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = fenText,
                    onValueChange = { raw ->
                        fenText = raw
                        val parsed = BoardEditorState.fromFen(raw).getOrNull()
                        if (parsed != null) {
                            editor = parsed.copy(
                                flipped = editor.flipped,
                                selectedTool = editor.selectedTool,
                            )
                            fenError = false
                        } else {
                            fenError = raw.isNotBlank()
                        }
                    },
                    label = { Text("FEN") },
                    singleLine = true,
                    isError = fenError,
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (fenError) {
                    Text(
                        text = stringResource(R.string.editor_invalid_fen_paste),
                        style = MaterialTheme.typography.bodySmall,
                        color = CoralError,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { clipboard.setText(AnnotatedString(currentFen)) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.editor_copy_fen), maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            val pasted = clipboard.getText()?.text?.trim().orEmpty()
                            if (pasted.isNotEmpty()) {
                                fenText = pasted
                                val parsed = BoardEditorState.fromFen(pasted).getOrNull()
                                if (parsed != null) {
                                    editor = parsed.copy(
                                        flipped = editor.flipped,
                                        selectedTool = editor.selectedTool,
                                    )
                                    fenError = false
                                } else {
                                    fenError = true
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.editor_paste_fen), maxLines = 1)
                    }
                }
            }
        }

        // Validation errors banner
        if (validationErrors.isNotEmpty()) {
            Surface(
                color = CoralError.copy(alpha = 0.14f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = CoralError,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.editor_invalid_position_title),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = CoralError,
                        )
                    }
                    validationErrors.forEach { err ->
                        Text(
                            text = "• ${stringResource(err.messageRes)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        // Launch CTAs (disabled whenever position is invalid)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = { onPlayFromFen(currentFen) },
                enabled = isValid && !fenError,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.editor_play_from_pos), maxLines = 1, fontSize = 13.sp)
            }
            OutlinedButton(
                onClick = { onAnalyzeFen(currentFen) },
                enabled = isValid && !fenError,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
            ) {
                Icon(Icons.Default.Analytics, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.editor_analyze_pos), maxLines = 1, fontSize = 13.sp)
            }
        }

        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun PalettePieceCell(
    piece: Piece,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(
                if (selected) ChessGreen.copy(alpha = 0.24f)
                else MaterialTheme.colorScheme.surfaceVariant
            )
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) ChessGreen else MaterialTheme.colorScheme.outline,
                shape = RoundedCornerShape(8.dp),
            )
            .clickable(onClick = onClick)
            .padding(3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawChessPiece(piece = piece, topLeft = Offset.Zero, sqSize = size.minDimension)
        }
    }
}

@Composable
private fun EditorBoardCanvas(
    state: BoardEditorState,
    boardTheme: BoardTheme,
    modifier: Modifier = Modifier,
    onTapSquare: (Int) -> Unit,
) {
    val textMeasurer = rememberTextMeasurer()
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(10.dp)),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { canvasSize = it }
                .pointerInput(state.flipped) {
                    detectTapGestures { offset ->
                        if (canvasSize.width <= 0 || canvasSize.height <= 0) return@detectTapGestures
                        val col = (offset.x / (canvasSize.width / 8f)).toInt()
                        val row = (offset.y / (canvasSize.height / 8f)).toInt()
                        if (col in 0..7 && row in 0..7) {
                            val file = if (state.flipped) 7 - col else col
                            val rank = if (state.flipped) row else 7 - row
                            onTapSquare(Squares.of(file, rank))
                        }
                    }
                },
        ) {
            val sqSize = size.width / 8f
            for (row in 0..7) {
                for (col in 0..7) {
                    val file = if (state.flipped) 7 - col else col
                    val rank = if (state.flipped) row else 7 - row
                    val sq = Squares.of(file, rank)
                    val isLight = (file + rank) % 2 == 1
                    val x = col * sqSize
                    val y = row * sqSize

                    drawRect(
                        color = if (isLight) boardTheme.lightSquare else boardTheme.darkSquare,
                        topLeft = Offset(x, y),
                        size = Size(sqSize + 0.5f, sqSize + 0.5f),
                    )

                    val labelColor = if (boardTheme == BoardTheme.OLED_MINIMAL) {
                        if (isLight) Color(0xFF6B6B73) else Color(0xFF5A5A62)
                    } else {
                        if (isLight) boardTheme.darkSquare else boardTheme.lightSquare
                    }
                    if (col == 0) {
                        val res = textMeasurer.measure(
                            ('1' + rank).toString(),
                            TextStyle(
                                fontSize = (sqSize * 0.21f).sp / density,
                                fontWeight = FontWeight.Bold,
                                color = labelColor,
                            ),
                        )
                        drawText(res, topLeft = Offset(x + sqSize * 0.06f, y + sqSize * 0.04f))
                    }
                    if (row == 7) {
                        val res = textMeasurer.measure(
                            ('a' + file).toString(),
                            TextStyle(
                                fontSize = (sqSize * 0.21f).sp / density,
                                fontWeight = FontWeight.Bold,
                                color = labelColor,
                            ),
                        )
                        drawText(
                            res,
                            topLeft = Offset(
                                x + sqSize - res.size.width - sqSize * 0.06f,
                                y + sqSize - res.size.height - sqSize * 0.03f,
                            ),
                        )
                    }

                    val piece = state.pieceAt(sq)
                    if (piece != null) {
                        drawChessPiece(piece = piece, topLeft = Offset(x, y), sqSize = sqSize)
                    }
                }
            }
        }
    }
}
