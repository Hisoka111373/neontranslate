# LiteRT-LM y MediaPipe cargan clases nativas por JNI.
-keep class com.google.ai.edge.litertlm.** { *; }
-keep class com.google.mediapipe.** { *; }

# ML Kit usa reflexión en algunos traductores y modelos descargados.
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.internal.mlkit_** { *; }

# org.json se usa para hablar con los servicios de traducción.
-keep class org.json.** { *; }

-dontwarn org.slf4j.**
-dontwarn com.google.auto.value.**

# tasks-audio referencia protos de MediaPipe que no vienen en el AAR.
# No se usan en tiempo de ejecución, solo se enlazan desde clases internas.
-dontwarn com.google.mediapipe.**
