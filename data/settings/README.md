# `:data:settings`: Settings and history

DataStore settings and the streak. `SessionHistoryRepository` saves each finished session as a JSON line in app-private storage and keeps the newest 1000. `SessionRepository` hands the last session to Feedback.
