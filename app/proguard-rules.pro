# 저장 파일을 읽고 쓰는 직렬화 코드를 남긴다.
-keepattributes *Annotation*, InnerClasses
-keep,includedescriptorclasses class dev.cheonha.core.**$$serializer { *; }
-keepclassmembers class dev.cheonha.core.** { *** Companion; }
-keepclasseswithmembers class dev.cheonha.core.** { kotlinx.serialization.KSerializer serializer(...); }
