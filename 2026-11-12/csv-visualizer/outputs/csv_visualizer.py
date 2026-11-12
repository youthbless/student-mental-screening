#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""批量读取 CSV 并自动生成可视化图表。

用法:
    python csv_visualizer.py                    # 扫描当前目录下所有 *.csv
    python csv_visualizer.py --dir data          # 扫描指定目录
    python csv_visualizer.py --file data/a.csv   # 只处理单个文件
    python csv_visualizer.py --out charts        # 指定输出目录（默认 ./charts）

依赖: pandas, matplotlib
"""

from __future__ import annotations

import argparse
import csv
import io
import math
import re
import sys
import warnings
from pathlib import Path

import matplotlib

matplotlib.use("Agg")  # 无界面环境下也能保存图片

import matplotlib.pyplot as plt
import pandas as pd
from matplotlib import font_manager
from matplotlib.ticker import MaxNLocator

ENCODING_CANDIDATES = ("utf-8-sig", "utf-8", "gbk", "gb18030")
CJK_FONT_CANDIDATES = [
    "Microsoft YaHei",
    "微软雅黑",
    "SimHei",
    "Noto Sans CJK SC",
    "Source Han Sans CN",
    "PingFang SC",
    "Hiragino Sans GB",
    "WenQuanYi Micro Hei",
    "DengXian",
    "SimSun",
    "KaiTi",
]
MAX_CATEGORY_LEVELS = 20  # 类别过多时只展示前 N 个
NUMERIC_PARSE_RATIO = 0.8  # 文本列转化为数值列所需的最低成功比例
DATETIME_PARSE_RATIO = 0.8  # 文本列转化为日期列所需的最低成功比例
MAX_PANELS_PER_FIGURE = 4
DPI = 150


class CsvSkipError(Exception):
    """文件可读，但没有可处理的数据或可绘制的列。"""


# ---------------------------------------------------------------------------
# 基础工具
# ---------------------------------------------------------------------------

def setup_chinese_font() -> str | None:
    """选择可用的中文字体，避免中文显示为方框。"""
    available = {f.name for f in font_manager.fontManager.ttflist}
    chosen = next((name for name in CJK_FONT_CANDIDATES if name in available), None)
    if chosen:
        plt.rcParams["font.sans-serif"] = [chosen, "DejaVu Sans"]
    else:
        plt.rcParams["font.sans-serif"] = ["DejaVu Sans"]
        print("警告: 未找到中文字体，中文可能显示为方框。")
    plt.rcParams["axes.unicode_minus"] = False  # 负号正常显示
    return chosen


def sniff_delimiter(text: str) -> str:
    sample = "\n".join(text.splitlines()[:20])
    try:
        return csv.Sniffer().sniff(sample, delimiters=",;\t|").delimiter
    except csv.Error:
        return ","


def read_csv_file(path: Path) -> tuple[pd.DataFrame, str, str]:
    """按候选编码依次尝试解码并读取 CSV。"""
    raw = path.read_bytes()
    if not raw.strip():
        raise CsvSkipError("空文件")

    last_error: Exception | None = None
    for encoding in ENCODING_CANDIDATES:
        try:
            text = raw.decode(encoding)
        except UnicodeDecodeError as exc:
            last_error = exc
            continue
        delimiter = sniff_delimiter(text)
        try:
            df = pd.read_csv(io.StringIO(text), sep=delimiter, skip_blank_lines=True)
        except pd.errors.EmptyDataError as exc:
            last_error = exc
            continue
        return df, encoding, delimiter

    raise ValueError(
        f"无法解码（已尝试 {', '.join(ENCODING_CANDIDATES)}）: {last_error}"
    )


def clean_columns(df: pd.DataFrame) -> pd.DataFrame:
    """清理列名首尾空格、BOM，并为空列名/重名列生成可用名称。"""
    seen: dict[str, int] = {}
    names: list[str] = []
    for index, column in enumerate(df.columns):
        name = str(column).replace("\ufeff", "").strip()
        if not name:
            name = f"列{index + 1}"
        if name in seen:
            seen[name] += 1
            name = f"{name}_{seen[name]}"
        else:
            seen[name] = 0
        names.append(name)
    df.columns = names
    return df


def classify_columns(df: pd.DataFrame) -> dict[str, list[str]]:
    """识别列类型，并把可转换的文本列就地转为数值/日期。"""
    buckets: dict[str, list[str]] = {
        "numeric": [],
        "datetime": [],
        "categorical": [],
        "text": [],
    }
    total_rows = len(df)

    for column in df.columns:
        series = df[column]
        nonnull = series.dropna()
        if nonnull.empty:
            buckets["text"].append(column)
            continue

        if pd.api.types.is_bool_dtype(series):
            buckets["categorical"].append(column)
            continue
        if pd.api.types.is_numeric_dtype(series):
            buckets["numeric"].append(column)
            continue
        if pd.api.types.is_datetime64_any_dtype(series):
            buckets["datetime"].append(column)
            continue

        text = nonnull.astype(str).str.strip()
        as_number = pd.to_numeric(text, errors="coerce")
        if as_number.notna().mean() >= NUMERIC_PARSE_RATIO:
            df[column] = pd.to_numeric(series.astype(str).str.strip(), errors="coerce")
            buckets["numeric"].append(column)
            continue

        with warnings.catch_warnings():
            warnings.simplefilter("ignore")
            as_datetime = pd.to_datetime(text, errors="coerce")
        if as_datetime.notna().mean() >= DATETIME_PARSE_RATIO:
            with warnings.catch_warnings():
                warnings.simplefilter("ignore")
                df[column] = pd.to_datetime(
                    series.astype(str).str.strip(), errors="coerce"
                )
            buckets["datetime"].append(column)
            continue

        unique_count = nonnull.nunique()
        if unique_count <= MAX_CATEGORY_LEVELS and unique_count <= max(
            2, total_rows * 0.5
        ):
            buckets["categorical"].append(column)
        else:
            buckets["text"].append(column)

    return buckets


def safe_stem(path: Path) -> str:
    stem = re.sub(r"[^\w\u4e00-\u9fff.-]+", "_", path.stem).strip("._")
    return stem or "data"


def display_path(path: Path) -> str:
    try:
        return str(path.relative_to(Path.cwd()))
    except ValueError:
        return str(path)


# ---------------------------------------------------------------------------
# 绘图
# ---------------------------------------------------------------------------

def _subplot_grid(count: int) -> tuple[plt.Figure, list[plt.Axes]]:
    columns = 2 if count > 1 else 1
    rows = math.ceil(count / columns)
    fig, axes = plt.subplots(
        rows, columns, figsize=(6.4 * columns, 4.2 * rows), squeeze=False
    )
    flat = list(axes.ravel())
    return fig, flat


def _save(fig: plt.Figure, out_dir: Path, name: str, generated: list[Path]) -> None:
    target = out_dir / name
    fig.tight_layout()
    fig.savefig(target, dpi=DPI, bbox_inches="tight")
    plt.close(fig)
    generated.append(target)


def plot_numeric(
    df: pd.DataFrame, columns: list[str], out_dir: Path, stem: str
) -> list[Path]:
    generated: list[Path] = []
    pages = [
        columns[i : i + MAX_PANELS_PER_FIGURE]
        for i in range(0, len(columns), MAX_PANELS_PER_FIGURE)
    ]
    for page_index, chunk in enumerate(pages, start=1):
        fig, axes = _subplot_grid(len(chunk))
        for ax, column in zip(axes, chunk):
            values = df[column].dropna()
            if values.empty:
                ax.axis("off")
                continue
            bins = int(min(30, max(5, round(math.sqrt(values.size) * 2))))
            ax.hist(values, bins=bins, color="#4c78a8", edgecolor="white")
            mean_value = values.mean()
            median_value = values.median()
            ax.axvline(
                mean_value,
                color="#d62728",
                linestyle="--",
                linewidth=1.4,
                label=f"均值 {mean_value:.2f}",
            )
            ax.axvline(
                median_value,
                color="#2ca02c",
                linestyle=":",
                linewidth=1.4,
                label=f"中位数 {median_value:.2f}",
            )
            ax.set_title(column)
            ax.set_xlabel(column)
            ax.set_ylabel("频数")
            ax.legend(fontsize=8, loc="upper right")
            ax.grid(axis="y", alpha=0.25)
        for ax in axes[len(chunk) :]:
            ax.axis("off")
        fig.suptitle(f"{stem} - 数值列分布", fontsize=13)
        suffix = "" if len(pages) == 1 else f"_{page_index}"
        _save(fig, out_dir, f"{stem}_numeric{suffix}.png", generated)
    return generated


def plot_categories(
    df: pd.DataFrame, columns: list[str], out_dir: Path, stem: str
) -> list[Path]:
    generated: list[Path] = []
    pages = [
        columns[i : i + MAX_PANELS_PER_FIGURE]
        for i in range(0, len(columns), MAX_PANELS_PER_FIGURE)
    ]
    for page_index, chunk in enumerate(pages, start=1):
        fig, axes = _subplot_grid(len(chunk))
        for ax, column in zip(axes, chunk):
            values = df[column].dropna().astype(str).str.strip()
            if values.empty:
                ax.axis("off")
                continue
            counts = values.value_counts().head(MAX_CATEGORY_LEVELS)[::-1]
            ax.barh(counts.index, counts.values, color="#59a14f")
            ax.set_title(column)
            ax.set_xlabel("记录数")
            ax.set_ylabel(column)
            ax.grid(axis="x", alpha=0.25)
            offset = max(counts.values) * 0.01 if len(counts) else 0
            for label in ax.get_yticklabels():
                label.set_fontsize(9)
            for y, value in enumerate(counts.values):
                ax.text(value + offset, y, str(value), va="center", fontsize=8)
        for ax in axes[len(chunk) :]:
            ax.axis("off")
        fig.suptitle(f"{stem} - 类别计数", fontsize=13)
        suffix = "" if len(pages) == 1 else f"_{page_index}"
        _save(fig, out_dir, f"{stem}_category{suffix}.png", generated)
    return generated


def _choose_frequency(span_days: float) -> tuple[str, str]:
    if span_days > 730:
        return "YS", "年"
    if span_days > 120:
        return "MS", "月"
    if span_days > 21:
        return "W", "周"
    return "D", "日"


def _thin_ticks(ax: plt.Axes, labels: list[str], max_ticks: int = 10) -> None:
    positions = list(range(len(labels)))
    step = max(1, math.ceil(len(labels) / max_ticks))
    ax.set_xticks(positions[::step])
    ax.set_xticklabels(labels[::step], rotation=30, ha="right", fontsize=8)


def plot_time_series(
    df: pd.DataFrame,
    date_column: str,
    numeric_columns: list[str],
    out_dir: Path,
    stem: str,
) -> Path | None:
    valid = df[df[date_column].notna()]
    if valid.empty:
        return None

    span_days = (valid[date_column].max() - valid[date_column].min()).total_seconds() / 86400
    freq, freq_label = _choose_frequency(span_days)

    work = valid.copy()
    work["_period"] = work[date_column].dt.to_period(freq)
    counts = work.groupby("_period").size()
    if counts.empty:
        return None

    if freq == "W":
        period_labels = [p.start_time.strftime("%Y-%m-%d") for p in counts.index]
    else:
        period_labels = [str(period) for period in counts.index]
    series_to_plot: list[tuple[str, str, pd.Series]] = [
        ("记录数", "条", counts)
    ]
    for column in numeric_columns[:3]:
        means = work.groupby("_period")[column].mean()
        series_to_plot.append((column, "均值", means))

    fig, axes = plt.subplots(
        len(series_to_plot), 1, figsize=(9, 3.4 * len(series_to_plot)), squeeze=False
    )
    for ax, (title, unit, series) in zip(axes.ravel(), series_to_plot):
        ax.plot(
            range(len(series)),
            series.to_numpy(),
            marker="o",
            linewidth=1.8,
            color="#4c78a8",
        )
        ax.set_title(f"{title}（按{freq_label}）")
        ax.set_xlabel(f"{date_column}（{freq_label}）")
        ax.set_ylabel(unit)
        ax.grid(alpha=0.25)
        if unit == "条":
            ax.set_ylim(bottom=0)
            ax.yaxis.set_major_locator(MaxNLocator(integer=True))
        _thin_ticks(ax, period_labels)
    fig.suptitle(f"{stem} - 时间聚合趋势", fontsize=13)
    fig.tight_layout()

    target = out_dir / f"{stem}_timeseries.png"
    fig.savefig(target, dpi=DPI, bbox_inches="tight")
    plt.close(fig)
    return target


# ---------------------------------------------------------------------------
# 主流程
# ---------------------------------------------------------------------------

KIND_LABELS = {
    "numeric": "数值",
    "datetime": "日期",
    "categorical": "类别",
    "text": "文本(不绘图)",
}


def process_file(path: Path, out_dir: Path) -> list[Path]:
    print(f"\n[{path.name}]")
    df, encoding, delimiter = read_csv_file(path)
    df = clean_columns(df)
    df = df.dropna(axis=0, how="all").dropna(axis=1, how="all")

    if df.empty or len(df) == 0:
        raise CsvSkipError("没有数据行")

    buckets = classify_columns(df)
    print(
        f"  编码: {encoding} | 分隔符: {delimiter!r} | "
        f"行数: {len(df)} | 列数: {len(df.columns)}"
    )
    print("  列信息:")
    for column in df.columns:
        kind = next(
            (name for name, cols in buckets.items() if column in cols), "text"
        )
        nonnull = int(df[column].notna().sum())
        unique = int(df[column].nunique(dropna=True))
        print(
            f"    - {column} [{KIND_LABELS[kind]}] "
            f"非空 {nonnull} 唯一 {unique}"
        )

    stem = safe_stem(path)
    generated: list[Path] = []
    generated.extend(plot_numeric(df, buckets["numeric"], out_dir, stem))
    generated.extend(plot_categories(df, buckets["categorical"], out_dir, stem))

    for date_column in buckets["datetime"]:
        chart = plot_time_series(
            df, date_column, buckets["numeric"], out_dir, stem
        )
        if chart:
            generated.append(chart)
            break  # 只按第一个可解析日期列聚合

    if not generated:
        raise CsvSkipError(
            "未发现可绘制的列（没有数值列、低基数类别列或可解析的日期列）"
        )

    print("  生成图表:")
    for file in generated:
        print(f"    - {display_path(file)}")
    return generated


def collect_files(args: argparse.Namespace) -> list[Path]:
    if args.file:
        path = Path(args.file).expanduser()
        if not path.is_file():
            print(f"文件不存在: {path}")
            return []
        return [path]

    directory = Path(args.dir).expanduser()
    if not directory.is_dir():
        print(f"目录不存在: {directory}")
        return []
    return sorted(directory.glob("*.csv"))


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(
        description="批量读取 CSV 并生成直方图、类别条形图和时间趋势图。"
    )
    parser.add_argument("--dir", default=".", help="扫描目录，默认当前目录")
    parser.add_argument("--file", help="只处理指定的单个 CSV 文件")
    parser.add_argument("--out", help="输出目录，默认当前目录下的 charts/")
    args = parser.parse_args(argv)

    out_dir = Path(args.out).expanduser() if args.out else Path.cwd() / "charts"
    out_dir.mkdir(parents=True, exist_ok=True)

    font = setup_chinese_font()
    print(f"中文字体: {font}" if font else "中文字体: 未找到，使用默认字体")

    files = collect_files(args)
    if not files:
        print("未找到可处理的 CSV 文件。")
        return 1

    print(f"待处理文件: {len(files)} 个")
    all_generated: list[Path] = []
    skipped = 0

    for path in files:
        try:
            all_generated.extend(process_file(path, out_dir))
        except CsvSkipError as exc:
            skipped += 1
            print(f"  跳过: {exc}")
        except Exception as exc:  # 单个文件失败不影响整批处理
            print(f"  处理失败: {type(exc).__name__}: {exc}")

    print("\n" + "=" * 50)
    print(f"处理完成: 文件 {len(files)} 个，跳过 {skipped} 个，生成图表 {len(all_generated)} 张")
    print(f"输出目录: {out_dir}")
    if all_generated:
        for file in all_generated:
            print(f"  - {file.name}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
