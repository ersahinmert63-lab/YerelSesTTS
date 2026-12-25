# YerelSes TTS

Android için **%100 çevrimdışı**, düşük gecikmeli ve duygulu yapay zeka destekli sistem TTS motoru (`android.intent.action.TTS_SERVICE`). **Supertonic 3 ONNX** (`ONNX Runtime 1.32.0`, 44.1 kHz) mimarisiyle **yalnızca 2 ses** sunar: **Türkçe · M1** ve **English · F1**.

## Özellikler (v2.0.0)

- **%100 Çevrimdışı Sistem TTS Motoru**: Android sistem ayarlarında ve **VoiceReader** içinde doğrudan seçilebilir.
- **Sadece 2 Doğal Ses**:
  - **Türkçe · M1** (erkek anlatıcı)
  - **English · F1** (kadın anlatıcı)
- **Ses Tonu Mikseri**: `style_ttl` / `style_dp` latent vektörlerini harmanlayarak okuma karakterini özelleştirme.
- **Diyalog Ses Farkı**: Tırnak içindeki diyalogları otomatik algılayıp anlatıcıdan farklı ton/vurguyla okuma.
- **Türkçe Telaffuz Sözlüğü**: 20 yerleşik kural ve uygulama içi düzenlenebilir özel telaffuz kuralları.
- **Çift Tamponlu (Double-Buffered) Akış**: Producer–Consumer mimarisiyle cümleler arası kesintisiz sentez ve oynatma.
- **XNNPACK Hızlandırma**: Snapdragon 8 Elite (ARM64) üzerinde otomatik XNNPACK hızlandırması ve CPU yedekleme (`RTF ~1.18` @ Stüdyo 8 adım).
- **Katlanabilir Ekran (Oppo Find N5) Uyumu**: `enableEdgeToEdge()`, `WindowInsets`, Türkçe arayüz ve yaylı basma animasyonları.

## Model Dosyaları (Git Dışında Tutulur)

Depo boyutunu küçük tutmak için `models_cache/` altındaki **Supertone/supertonic-3** ONNX model dosyaları (`~408 MB`) `.gitignore` ile hariç tutulmuştur.

Gerekli 8 dosya uygulama özel deposuna (`/data/user/0/com.antigravity.yerelses/files/models/`) kopyalanmalıdır:
- `duration_predictor.onnx`
- `text_encoder.onnx`
- `vector_estimator.onnx`
- `vocoder.onnx`
- `tts.json`
- `unicode_indexer.json`
- `M1.json` (Türkçe)
- `F1.json` (İngilizce)

> **Android 17 Notu:** `adb push` ile `/sdcard/Android/data/...` dizinine atılan dosyalar `shell` sahipliğinde kaldığı için uygulama tarafından okunamayabilir; dosyaları `run-as com.antigravity.yerelses` ile uygulama özel `files/models/` dizinine kopyalamanız önerilir.

## Derleme ve Kurulum

Gereksinimler: **JDK 17**, **Android SDK (API 35)**, **Gradle 8.11.1**.

```bash
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```
