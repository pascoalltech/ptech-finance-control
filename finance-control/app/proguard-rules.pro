# Entidades do Room e enums usados no banco
-keep class br.pascoalltech.financecontrol.data.** { *; }
-keep enum br.pascoalltech.financecontrol.domain.** { *; }
-keep class * extends androidx.work.ListenableWorker { <init>(...); }
