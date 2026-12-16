# v159 - build fix (versionCode 67, versionName 1.0.40)

## Kya fix hua
- GlossBar.kt (line 92): `p.color = 0x99FFFFFF` Int se bada literal tha (Long ban jaata hai) -> compile error.
  Ab `0x99FFFFFF.toInt()`. Poore project mein aisa doosra literal nahi mila.
- assets/manifest.txt: credits.txt ka size galat tha ("Damaged file" start par aa sakta tha) -> sync kiya.
- Version: versionCode 66 -> 67, versionName 1.0.39 -> 1.0.40.

## Dhyan do
- Yahan compile nahi hua (Android SDK / Kotlin compiler nahi). Static audit mein baaki koi error nahi mila.
- Build fail ho to GitHub Actions log ka `e:` / `What went wrong` wala text bhej do.
- gradle-wrapper.jar is zip mein nahi hai: GitHub Actions / Android Studio se build karo.
