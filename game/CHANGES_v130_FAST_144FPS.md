# v130 - 144 FPS support + tez loading

## 144 Hz / high refresh rate (naya Refresh.kt)
- Pehle game kabhi high refresh rate maangta hi nahi tha, isliye zyadatar phone par 60 Hz par chalta tha.
- Ab MainActivity (start + har onResume) screen ka sabse tez mode (same resolution, 90 / 120 / 144 Hz) maangta hai.
- 3D surface (GameScreen + lobby avatar) par Android 11+ ke liye `Surface.setFrameRate` bhi lagaya.
- Game ka logic `dt` (time) se chalta hai, to 144 FPS par speed same rehti hai.
- Phone ka Battery-saver / "Smooth display" setting band ho to phone khud limit kar sakta hai.

## Halka bojh (144 FPS par zaroori)
- HUD (Canvas) 90 Hz+ screen par ~72 baar/second redraw hota hai (pehle har frame). 3D poora 144 par chalta hai. 60 Hz screen par pehle jaisa.
- Har frame ka coordinates text (`String.format`) ab 8 frame me ek baar - har second ka kachra (GC) kam.

## Fast loading
- AssetPreloader: 45 MB assets ek baar check hone ke baad us install ke liye yaad rehta hai - agli baar se turant aage (naya install / update hone par phir ek baar check).
- Pehli baar 4 threads se parallel padhta hai.
- Loading bar ka "fill" 0.12 -> 0.3 tez, aur 100% ke baad ka intezaar 450 ms -> 120 ms.

## Abhi bhi nahi hua
Phone par dekha / naapa nahi (yahan Android SDK nahi). Kotlin ka compile-check nahi ho paya (sirf Android classes wale errors aate hain, koi naya asli error nahi dikha).
GitHub Actions build karke dekho; error aaye to `e:` wali lines bhejo. FPS counter (HUD ke upar) se dekho kitna aa raha hai.
