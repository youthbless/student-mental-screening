# CSV 自动可视化脚本

批量读取 CSV，自动识别列类型并生成 PNG 图表。依赖仅 `pandas` 与 `matplotlib`。

## 安装与运行

```powershell
pip install -r requirements.txt

# 扫描当前目录下所有 *.csv
python csv_visualizer.py

# 指定目录 / 单个文件 / 输出目录
python csv_visualizer.py --dir "D:\data"
python csv_visualizer.py --file sample_students.csv
python csv_visualizer.py --file sample_students.csv --out charts
```

## 识别与输出规则

| 列类型 | 判定方式 | 图形 |
| --- | --- | --- |
| 数值 | 原生数值列，或 ≥80% 内容可转为数字的文本列 | 分布直方图，标注均值（红虚线）与中位数（绿点线） |
| 日期 | 原生日期列，或 ≥80% 内容可解析为日期的文本列 | 按时间聚合的折线图（记录数 + 数值列均值；跨度决定按日/周/月/年聚合） |
| 类别 | 文本列且唯一值 ≤ 20 且不超过总行数一半 | 类别计数水平条形图（最多展示前 20 类） |
| 文本 | 唯一值过多的文本列 | 仅在列信息中列出，不绘图 |

- 每个 CSV 生成 `<文件名>_numeric.png`、`<文件名>_category.png`、`<文件名>_timeseries.png` 中的一张或多张，默认写入 `charts/`。
- 编码按 `utf-8-sig → utf-8 → gbk → gb18030` 依次尝试，自动识别逗号/分号/制表符/竖线分隔符；列名首尾空格与 BOM 会被清理。
- 空文件、无数据行、无可用列的 CSV 会打印提示并跳过，不中断整批处理；缺失值在绘图前剔除，不报错。
- 中文显示使用系统中文字体回退（Microsoft YaHei / SimHei / Noto Sans CJK 等），并关闭 Unicode 负号问题。

## 样本

`sample_students.csv` 含 14 行模拟筛查记录（3 列数值、2 列类别、1 列日期、1 列高基数备注），可直接运行验证：

```powershell
python csv_visualizer.py --file sample_students.csv
```
