#!/usr/bin/env python3
"""Builds an Android SQLite / Room-compatible offline `chess_data.db` asset.

Data sources:
1. Lichess open puzzle database (streamed directly from `.csv.zst`, never extracted to disk):
   https://database.lichess.org/lichess_db_puzzle.csv.zst
2. Lichess ECO openings TSV files (`a.tsv`..`e.tsv`):
   https://github.com/lichess-org/chess-openings
"""

from __future__ import annotations

import argparse
import csv
import io
import os
import sqlite3
import sys
import time
import urllib.request
from pathlib import Path

import chess
import chess.pgn
import zstandard

PUZZLES_URL = "https://database.lichess.org/lichess_db_puzzle.csv.zst"
OPENINGS_BASE_URL = (
    "https://raw.githubusercontent.com/lichess-org/chess-openings/master/{}.tsv"
)
OPENING_FILES = ("a", "b", "c", "d", "e")
USER_AGENT = "ChessTrainer-DataBuilder/1.0 (offline Android chess app)"

DEFAULT_OUTPUT = Path(__file__).resolve().parent / "chess_data.db"


def make_rating_bands(per_band: int, top_band: int) -> list[tuple[int, int, int]]:
    """Returns list of `(min_rating, max_rating_inclusive, quota)` across 800..=2500."""
    bands: list[tuple[int, int, int]] = []
    for lo in range(800, 2400, 200):
        bands.append((lo, lo + 199, per_band))
    bands.append((2400, 2500, top_band))
    return bands


def band_index_for(rating: int) -> int | None:
    if rating < 800 or rating > 2500:
        return None
    if rating >= 2400:
        return 8
    return (rating - 800) // 200


def create_schema(conn: sqlite3.Connection) -> None:
    conn.executescript(
        """
        CREATE TABLE puzzles (
            id TEXT PRIMARY KEY NOT NULL,
            fen TEXT NOT NULL,
            moves TEXT NOT NULL,
            rating INTEGER NOT NULL,
            popularity INTEGER NOT NULL,
            themes TEXT NOT NULL
        );

        CREATE TABLE puzzle_themes (
            puzzle_id TEXT NOT NULL,
            theme TEXT NOT NULL,
            PRIMARY KEY (theme, puzzle_id)
        );

        CREATE TABLE openings (
            epd TEXT PRIMARY KEY NOT NULL,
            eco TEXT NOT NULL,
            name TEXT NOT NULL,
            pgn TEXT NOT NULL,
            uci TEXT NOT NULL
        );
        """
    )


def create_indexes(conn: sqlite3.Connection) -> None:
    conn.executescript(
        """
        CREATE INDEX index_puzzles_rating
            ON puzzles (rating);
        """
    )


def open_url_stream(url: str, timeout: int = 60):
    req = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
    return urllib.request.urlopen(req, timeout=timeout)


def ingest_puzzles(
    conn: sqlite3.Connection,
    bands: list[tuple[int, int, int]],
    min_popularity: int,
    min_plays: int,
    batch_size: int = 2000,
) -> tuple[int, int]:
    """Streams Lichess `.csv.zst` without writing raw data to disk."""
    quotas = [q for _, _, q in bands]
    counts = [0] * len(bands)
    target_total = sum(quotas)
    remaining_bands = sum(1 for q in quotas if q > 0)

    puzzle_batch: list[tuple[str, str, str, int, int, str]] = []
    theme_batch: list[tuple[str, str]] = []
    rows_scanned = 0
    inserted = 0
    seen_ids: set[str] = set()

    print(f"[1/3] Streaming puzzles from {PUZZLES_URL}")
    print(
        f"      Filter: Popularity >= {min_popularity}, NbPlays >= {min_plays}, "
        f"Rating 800..2500 | Target total: {target_total:,}"
    )
    t0 = time.monotonic()

    dctx = zstandard.ZstdDecompressor()
    with open_url_stream(PUZZLES_URL, timeout=60) as resp:
        with dctx.stream_reader(resp) as reader:
            text_stream = io.TextIOWrapper(reader, encoding="utf-8", newline="")
            csv_reader = csv.reader(text_stream)

            header = next(csv_reader, None)
            if not header:
                raise RuntimeError("Empty Lichess puzzle CSV stream")
            col = {name: idx for idx, name in enumerate(header)}
            required_cols = (
                "PuzzleId",
                "FEN",
                "Moves",
                "Rating",
                "Popularity",
                "NbPlays",
                "Themes",
            )
            for req_col in required_cols:
                if req_col not in col:
                    raise RuntimeError(f"Missing column '{req_col}' in header: {header}")

            i_id = col["PuzzleId"]
            i_fen = col["FEN"]
            i_moves = col["Moves"]
            i_rating = col["Rating"]
            i_pop = col["Popularity"]
            i_plays = col["NbPlays"]
            i_themes = col["Themes"]

            for row in csv_reader:
                rows_scanned += 1
                try:
                    rating = int(row[i_rating])
                    b_idx = band_index_for(rating)
                    if b_idx is None or counts[b_idx] >= quotas[b_idx]:
                        continue

                    popularity = int(row[i_pop])
                    if popularity < min_popularity:
                        continue

                    nb_plays = int(row[i_plays])
                    if nb_plays < min_plays:
                        continue

                    puzzle_id = row[i_id].strip()
                    if not puzzle_id or puzzle_id in seen_ids:
                        continue
                    fen = row[i_fen].strip()
                    moves = row[i_moves].strip()
                    themes = " ".join(row[i_themes].split())
                    if not fen or not moves or not themes:
                        continue
                except (ValueError, IndexError):
                    continue

                seen_ids.add(puzzle_id)
                counts[b_idx] += 1
                inserted += 1

                puzzle_batch.append(
                    (puzzle_id, fen, moves, rating, popularity, themes)
                )
                for theme in dict.fromkeys(themes.split()):
                    theme_batch.append((puzzle_id, theme))

                if len(puzzle_batch) >= batch_size:
                    conn.executemany(
                        "INSERT INTO puzzles (id, fen, moves, rating, popularity, themes) "
                        "VALUES (?, ?, ?, ?, ?, ?)",
                        puzzle_batch,
                    )
                    conn.executemany(
                        "INSERT OR IGNORE INTO puzzle_themes (puzzle_id, theme) "
                        "VALUES (?, ?)",
                        theme_batch,
                    )
                    puzzle_batch.clear()
                    theme_batch.clear()

                if counts[b_idx] == quotas[b_idx]:
                    remaining_bands -= 1
                    lo, hi, q = bands[b_idx]
                    elapsed = time.monotonic() - t0
                    print(
                        f"      Band {lo}-{hi} FULL ({q:,}) | "
                        f"Collected: {inserted:,}/{target_total:,} | "
                        f"Scanned: {rows_scanned:,} | {elapsed:.1f}s"
                    )
                    if remaining_bands == 0:
                        break

                if inserted % 10000 == 0:
                    elapsed = time.monotonic() - t0
                    print(
                        f"      Progress: {inserted:,}/{target_total:,} "
                        f"(scanned {rows_scanned:,}, {elapsed:.1f}s)"
                    )

    if puzzle_batch:
        conn.executemany(
            "INSERT INTO puzzles (id, fen, moves, rating, popularity, themes) "
            "VALUES (?, ?, ?, ?, ?, ?)",
            puzzle_batch,
        )
        conn.executemany(
            "INSERT OR IGNORE INTO puzzle_themes (puzzle_id, theme) "
            "VALUES (?, ?)",
            theme_batch,
        )

    conn.commit()
    elapsed = time.monotonic() - t0
    print(
        f"      Done: {inserted:,} puzzles inserted "
        f"(scanned {rows_scanned:,} rows in {elapsed:.1f}s)"
    )
    return inserted, rows_scanned


def ingest_openings(conn: sqlite3.Connection) -> tuple[int, int]:
    """Downloads ECO TSV files `a.tsv`..`e.tsv`, computes normalized EPD & UCI moves."""
    print("[2/3] Downloading ECO openings from lichess-org/chess-openings")
    t0 = time.monotonic()
    rows_read = 0
    batch: list[tuple[str, str, str, str, str]] = []

    for letter in OPENING_FILES:
        url = OPENINGS_BASE_URL.format(letter)
        with open_url_stream(url, timeout=30) as resp:
            raw_text = resp.read().decode("utf-8")
        reader = csv.DictReader(io.StringIO(raw_text), delimiter="\t")
        letter_count = 0
        for rec in reader:
            eco = (rec.get("eco") or "").strip()
            name = (rec.get("name") or "").strip()
            pgn_text = (rec.get("pgn") or "").strip()
            if not eco or not name or not pgn_text:
                continue

            game = chess.pgn.read_game(io.StringIO(pgn_text))
            if game is None:
                continue

            board = game.board()
            uci_moves: list[str] = []
            for mv in game.mainline_moves():
                uci_moves.append(mv.uci())
                board.push(mv)

            epd = board.epd()
            uci_str = " ".join(uci_moves)
            batch.append((epd, eco, name, pgn_text, uci_str))
            rows_read += 1
            letter_count += 1
        print(f"      {letter}.tsv: {letter_count:,} openings parsed")

    conn.executemany(
        "INSERT OR IGNORE INTO openings (epd, eco, name, pgn, uci) "
        "VALUES (?, ?, ?, ?, ?)",
        batch,
    )
    conn.commit()
    inserted = conn.execute("SELECT COUNT(*) FROM openings").fetchone()[0]
    elapsed = time.monotonic() - t0
    print(
        f"      Done: {inserted:,} unique EPD openings inserted "
        f"(from {rows_read:,} TSV rows in {elapsed:.1f}s)"
    )
    return inserted, rows_read


def optimize_for_android(conn: sqlite3.Connection, db_path: Path) -> None:
    print("[3/3] Creating indexes and optimizing SQLite for Android assets/")
    create_indexes(conn)
    conn.commit()
    conn.execute("PRAGMA journal_mode=DELETE;").fetchall()
    conn.execute("PRAGMA synchronous=FULL;")
    conn.execute("ANALYZE;")
    conn.execute("VACUUM;")
    conn.commit()

    # Check sidecar leftovers after closing is done by caller too.
    mode = conn.execute("PRAGMA journal_mode;").fetchone()[0]
    print(f"      journal_mode={mode}")
    print(f"      Output file: {db_path}")


def verify_database(db_path: Path, bands: list[tuple[int, int, int]]) -> None:
    if not db_path.exists():
        raise FileNotFoundError(f"Database not found: {db_path}")

    size_bytes = db_path.stat().st_size
    size_mb = size_bytes / (1024 * 1024)

    sidecars = [
        db_path.with_name(db_path.name + suffix)
        for suffix in ("-wal", "-shm", "-journal")
        if db_path.with_name(db_path.name + suffix).exists()
    ]

    conn = sqlite3.connect(f"file:{db_path}?mode=ro", uri=True)
    try:
        journal_mode = conn.execute("PRAGMA journal_mode;").fetchone()[0]
        total_puzzles = conn.execute("SELECT COUNT(*) FROM puzzles;").fetchone()[0]
        total_theme_links = conn.execute(
            "SELECT COUNT(*) FROM puzzle_themes;"
        ).fetchone()[0]
        total_openings = conn.execute("SELECT COUNT(*) FROM openings;").fetchone()[0]

        print("\n=== VERIFICATION REPORT ===")
        print(f"File: {db_path}")
        print(f"Size: {size_mb:.2f} MB ({size_bytes:,} bytes)")
        print(f"journal_mode: {journal_mode}")
        print(f"Leftover sidecars (-wal/-shm/-journal): {[p.name for p in sidecars]}")
        print(
            f"Totals: puzzles={total_puzzles:,}, "
            f"puzzle_themes={total_theme_links:,}, openings={total_openings:,}"
        )

        print("\n--- Rating Band Distribution ---")
        for lo, hi, _ in bands:
            cnt = conn.execute(
                "SELECT COUNT(*) FROM puzzles WHERE rating BETWEEN ? AND ?",
                (lo, hi),
            ).fetchone()[0]
            print(f"  {lo:4d}-{hi:4d}: {cnt:6,}")

        print("\n--- Top 10 Themes ---")
        top_themes = conn.execute(
            """
            SELECT theme, COUNT(*) AS cnt
            FROM puzzle_themes
            GROUP BY theme
            ORDER BY cnt DESC, theme ASC
            LIMIT 10
            """
        ).fetchall()
        for rank, (theme, cnt) in enumerate(top_themes, start=1):
            print(f"  {rank:2d}. {theme:<22} {cnt:6,}")

        print("\n--- ECO Openings Breakdown ---")
        for letter in ("A", "B", "C", "D", "E"):
            cnt = conn.execute(
                "SELECT COUNT(*) FROM openings WHERE eco LIKE ?",
                (f"{letter}%",),
            ).fetchone()[0]
            print(f"  ECO {letter}: {cnt:5,}")

        print("\n--- Sample Query 1: Top 5 'fork' puzzles (rating 1400..1599) ---")
        q1 = """
            SELECT p.id, p.rating, p.popularity, p.moves, p.themes
            FROM puzzle_themes pt
            JOIN puzzles p ON p.id = pt.puzzle_id
            WHERE pt.theme = ? AND p.rating BETWEEN ? AND ?
            ORDER BY p.popularity DESC, p.rating ASC
            LIMIT 5
        """
        q1_plan = conn.execute(
            f"EXPLAIN QUERY PLAN {q1}", ("fork", 1400, 1599)
        ).fetchall()
        print("  Plan:", " | ".join(row[3] for row in q1_plan))
        for row in conn.execute(q1, ("fork", 1400, 1599)).fetchall():
            print(f"  {row}")

        print("\n--- Sample Query 2: Normalized EPD opening lookups ---")
        test_lines = [
            ["e2e4", "c7c5"],
            ["e2e4", "e7e5", "g1f3", "b8c6", "f1b5"],
        ]
        q2 = "SELECT eco, name, pgn, uci, epd FROM openings WHERE epd = ?"
        for uci_seq in test_lines:
            board = chess.Board()
            for mv in uci_seq:
                board.push_uci(mv)
            epd = board.epd()
            q2_plan = conn.execute(f"EXPLAIN QUERY PLAN {q2}", (epd,)).fetchall()
            row = conn.execute(q2, (epd,)).fetchone()
            print(f"  EPD: {epd}")
            print("  Plan:", " | ".join(r[3] for r in q2_plan))
            print(f"  Result: {row}")
    finally:
        conn.close()


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(
        description="Build offline chess_data.db for Android SQLite / Room."
    )
    parser.add_argument(
        "--output",
        type=Path,
        default=DEFAULT_OUTPUT,
        help=f"Output SQLite file path (default: {DEFAULT_OUTPUT})",
    )
    parser.add_argument(
        "--per-band",
        type=int,
        default=7000,
        help="Quota for each 200-point rating band from 800 to 2399 (default: 7000)",
    )
    parser.add_argument(
        "--top-band",
        type=int,
        default=4000,
        help="Quota for the top band 2400..2500 (default: 4000)",
    )
    parser.add_argument(
        "--min-popularity",
        type=int,
        default=85,
        help="Minimum Lichess puzzle popularity (default: 85)",
    )
    parser.add_argument(
        "--min-plays",
        type=int,
        default=200,
        help="Minimum Lichess puzzle play count (default: 200)",
    )
    parser.add_argument(
        "--verify-only",
        action="store_true",
        help="Skip downloading and only run verification report on existing DB.",
    )
    return parser.parse_args()


def main() -> int:
    args = parse_args()
    db_path: Path = args.output.resolve()
    bands = make_rating_bands(args.per_band, args.top_band)

    if args.verify_only:
        verify_database(db_path, bands)
        return 0

    db_path.parent.mkdir(parents=True, exist_ok=True)
    tmp_path = db_path.with_name(db_path.name + ".tmp")
    for p in (
        tmp_path,
        tmp_path.with_name(tmp_path.name + "-wal"),
        tmp_path.with_name(tmp_path.name + "-shm"),
        tmp_path.with_name(tmp_path.name + "-journal"),
    ):
        if p.exists():
            p.unlink()

    conn = sqlite3.connect(tmp_path)
    try:
        conn.execute("PRAGMA journal_mode=MEMORY;")
        conn.execute("PRAGMA synchronous=OFF;")
        create_schema(conn)
        ingest_puzzles(conn, bands, args.min_popularity, args.min_plays)
        ingest_openings(conn)
        optimize_for_android(conn, db_path)
    except Exception:
        conn.close()
        if tmp_path.exists():
            tmp_path.unlink()
        raise
    conn.close()

    # Atomically replace final DB and clean any stray sidecars.
    os.replace(tmp_path, db_path)
    for suffix in ("-wal", "-shm", "-journal"):
        sc = db_path.with_name(db_path.name + suffix)
        if sc.exists():
            sc.unlink()

    verify_database(db_path, bands)
    return 0


if __name__ == "__main__":
    sys.exit(main())
