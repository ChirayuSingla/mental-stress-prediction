# SWELL-KW data and provenance

Use a locally licensed copy of `Behavioral-features - per minute.xlsx`. Preprocessing reads the `SWELLdata` sheet. The raw workbook, derived data, and preprocessing audit stay out of Git.

| Stage | Data |
| --- | --- |
| Raw workbook | 3,139 minute rows, 172 columns, 25 participants |
| Labeled task minutes | 2,688 rows after excluding 451 unlabeled relaxation minutes |
| Training observations | 75 participant, block, and condition groups |

The target is the continuous questionnaire field `Stress`, renamed `stress`. Training uses computer-interaction measurements. The [root README](../../README.md#real-swell-preprocessing) explains how preprocessing handles missing counters and ratios.

Follow the [setup instructions](../../README.md#setup-and-launch) to run the preprocessor before training. Synthetic data is for demonstrations and tests. The training pipeline rejects it. `LIVE_DESKTOP` exports carry separate ordinal self-reports and cannot serve as SWELL questionnaire observations.

Cite Koldijk et al. (ICMI 2014) and follow the SWELL-KW download agreement. [Dataset paper](https://doi.org/10.1145/2663204.2663257)
