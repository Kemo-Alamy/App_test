# Tasks 3D — تطبيق مهام أندرويد (Google Tasks Logic + 3D Motion UI)

تطبيق أندرويد أصلي مبني بلغة **Kotlin** و**Jetpack Compose** يحاكي منطق **Google Tasks** بالكامل مع تصميم ثلاثي الأبعاد وحركي (3D Depth + Glassmorphism + Spring Physics) ودعم كامل للغتين **العربية (RTL)** و**الإنجليزية (LTR)** وحفظ محلي عبر **Room Database**.

## المميزات المضافة
- واجهة 3D زجاجية (Glassmorphism) مع خلفيات متحركة وحركات فيزيائية (Spring Physics).
- منطق Google Tasks الكامل: قوائم متعددة، مهام فرعية (Subtasks)، تواريخ وأوقات، تمييز بنجمة، فرز، وقسم المكتملة مع التراجع (Undo).
- شريط بحث فوري في المهام والملاحظات.
- مؤشر إنجاز يومي متحرك (Progress Banner).
- أزرار تاريخ سريعة (اليوم / غداً / الأسبوع القادم).
- مستويات أولوية للمهام (عادي / متوسط / عاجل) مع اهتزاز تفاعلي (Haptic Feedback).

## خطوات بناء ملف الـ APK عبر GitHub Actions
1. أنشئ مستودعاً جديداً (Repository) على GitHub.
2. فك ضغط الملف وارفع جميع الملفات (بما فيها مجلد `.github` المخفي) إلى فرع `main`.
3. افتح تبويب **Actions** وانتظر اكتمال بناء **Build Android APK**.
4. حمّل ملف **`Tasks3D-Debug-APK`** من قسم **Artifacts** وفك ضغطه لتثبيت الـ APK.
