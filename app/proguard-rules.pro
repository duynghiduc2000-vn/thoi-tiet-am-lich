# ---------------------------------------------------------------------------
# Luật R8 cho bản release.
# Widget, receiver, activity, service khai báo trong AndroidManifest và các lớp được tham chiếu trực tiếp
# trong mã (enum WidgetStyle...) sẽ tự được giữ, không cần liệt kê ở đây.
# ---------------------------------------------------------------------------

# Giữ số dòng để CrashLogger / log lỗi còn đọc được (đối chiếu bằng file mapping.txt do build sinh ra)
-keepattributes SourceFile,LineNumberTable,*Annotation*,Signature,InnerClasses,EnclosingMethod
-renamesourcefileattribute SourceFile

# WorkManager tạo Worker bằng tên lớp lúc chạy (reflection): CheckInReminderWorker, LedgerPaydayWorker, worker thời tiết...
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
