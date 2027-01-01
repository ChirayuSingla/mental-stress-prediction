# Consent, storage and interpretation

The desktop requires an affirmative response before starting a live session and registering native input listeners. The synthetic demo skips native collection. An active tray icon allows a session to continue after the window closes. Pause discards partial measurements. Quit stops the scheduler and closes storage.

Key codes are used briefly to count categories and pair presses with releases. Cursor geometry contributes to motion summaries. The foreground process name is used in memory for categorization and switch detection. Stored interactions consist of window-level summaries. The database also contains session metadata, optional reports, baselines and inference records.

The Java request sends the session feature vector, recent score summaries and a demo flag to the configured service. The default address is 127.0.0.1. Changing ML_BASE_URL changes who receives those summaries. Participant codes and foreground categories stay on the desktop. Data protection relies on the local account, filesystem and database configuration. Aggregate behavioral measurements may still identify a participant.

**Settings → Delete participant records** removes the current local participant record and related database rows. Exported CSV files, backups and previous repository history have independent lifecycles. The desktop maintains a separate pseudo-participant for synthetic sessions. Use a unique participant code and retain the mode labels on exports.

The reference comes from the training questionnaires. Its score is independent of the desktop observations. Typing and pointer rates, baseline deviations and self-reports are descriptive. Activity and history heuristics lack validation as measures of health. Research use requires informed consent and the applicable dataset agreement.

The source license applies to project code. Obtain the SWELL-KW files under the dataset owner's research terms. Keep licensed input, participant-level results and fitted files local. [Data provenance](../ml/data/README.md)
