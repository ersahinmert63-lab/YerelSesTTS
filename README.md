# YerelSes TTS

Android için **%100 çevrimdışı**, düşük gecikmeli ve duygulu yapay zeka destekli sistem TTS motoru (`android.intent.action.TTS_SERVICE`). **Supertonic 3 ONNX** (`ONNX Runtime 1.32.0`, 44.1 kHz) mimarisiyle **yalnızca 2 ses** sunar: **Türkçe · M1** ve **English · F1**.

## Özellikler (v2.2.0)

- **120 FPS Animasyon & Haptik Deneyim (v2.2.0)**: Başlıkta dönen yörüngeli `NeuralVoiceOrb`, **Canlı Test Alanı** içinde `LivingWaveBackdrop` harmonik dalgası, şekil değiştiren ve parlayan Oynat/Durdur butonu, yaylı sözlük paneli ve tüm kontrollerde dokunsal (haptic) geri bildirim.

- **%100 Çevrimdışı Sistem TTS Motoru**: Android sistem ayarlarında ve **VoiceReader** içinde doğrudan seçilebilir.
- **Sahne Ön Ayarları**: Tek dokunuşla hız, ifade seviyesi, ton karışımı, vurgu ve diyalog farkını ayarlayan profiller (**Sakin**, **Roman**, **Haber**, **Dramatik**).
- **WAV Dışa Aktarma**: Metin alanındaki içeriği %100 çevrimdışı olarak 44.1 kHz mono `.wav` dosyasına dönüştürüp kaydetme.
- **Sözlük JSON İçe / Dışa Aktarma**: Kitap/yazar bazlı Türkçe telaffuz sözlüğü kurallarını JSON olarak yedekleme ve paylaşma.
- **Sadece 2 Doğal Ses**: **Türkçe · M1** (erkek anlatıcı) ve **English · F1** (kadın anlatıcı).
- **Ses Tonu Mikseri & Diyalog Ses Farkı**: `style_ttl` / `style_dp` latent vektör harmanlama ve tırnak içi diyaloglarda otomatik ton farkı.
- **Çift Tamponlu (Double-Buffered) Akış & XNNPACK**: Snapdragon 8 Elite ARM64 üzerinde hızlandırılmış kesintisiz sentez (`RTF ~1.18` @ Stüdyo 8 adım).
- **Katlanabilir Ekran (Oppo Find N5) Uyumu**: `enableEdgeToEdge()`, `WindowInsets`, Türkçe arayüz ve yaylı basma animasyonları.

## Otomatik Release APK (GitHub Actions)

`v*` etiketli her push işleminde (ör. `git tag v2.1.0 && git push origin v2.1.0`), [`.github/workflows/android-release.yml`](.github/workflows/android-release.yml) otomatik olarak APK derler ve Releases sayfasına yükler.

## Model Dosyaları (Git Dışında Tutulur)

`models_cache/` altındaki **Supertone/supertonic-3** ONNX model dosyaları (`~408 MB`) `.gitignore` ile hariç tutulmuştur. Gerekli 8 dosya uygulama özel deposuna (`/data/user/0/com.antigravity.yerelses/files/models/`) kopyalanmalıdır: `duration_predictor.onnx`, `text_encoder.onnx`, `vector_estimator.onnx`, `vocoder.onnx`, `tts.json`, `unicode_indexer.json`, `M1.json`, `F1.json`.

## Derleme ve Kurulum

```bash
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```
