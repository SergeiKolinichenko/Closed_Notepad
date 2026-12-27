# Room, Dagger, WorkManager and Compose ship their own consumer rules.
# Workers are created by RemovedNoteListWorkerFactory through their class name.
-keep class * extends androidx.work.ListenableWorker

# Widget actions are created by Glance through their class name.
-keep class * implements androidx.glance.appwidget.action.ActionCallback
