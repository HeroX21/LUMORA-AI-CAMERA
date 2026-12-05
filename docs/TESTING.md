# Testing & Quality Assurance — LUMORA AI CAMERA

## 1. Unit Tests (`app/src/test/java/com/example/ExampleUnitTest.kt`)
- **Reversibility at Intensity 0**: Verifies exact RGB identity when `intensity == 0`.
- **White Balance**: Verifies warm/cool channel adaptation within `[0, 1]`.
- **Exposure & Dynamic Range**: Verifies shadow lift (`+18%` target) and highlight recovery (`-25%` target).
- **Tone Mapping**: Verifies filmic S-curve midtone contrast expansion.
- **Selective Color Grading**: Verifies emerald green foliage and azure sky blue enhancement.
- **Skin Protection**: Verifies chromatic + facial bounding box skin mask calculation and shift dampening.
- **AI Parameter Validation**: Verifies `EnhancementParametersValidator` clamps out-of-range values and rejects malformed JSON.
- **EXIF Orientation**: Verifies EXIF rotation constant mapping and `inSampleSize` calculation.

## 2. Robolectric & Golden-Image Regression Tests (`app/src/test/java/com/example/ExampleRobolectricTest.kt`)
- **Room Database CRUD**: Verifies `PhotoEntity` dual-URI storage, `EditHistoryEntity`, `CameraSettingsEntity`, and `AISettingsEntity`.
- **9-Scenario Golden-Image Regression Suite**: Tests *Outdoor Portrait*, *Landscape*, *Green Foliage*, *Blue Skies*, *Sunset Photograph*, *Indoor Lighting*, *Night Photograph*, *Low-Light Portrait*, and *High-Contrast Scene* for resolution preservation, highlight clipping (`< 5%`), and zero-intensity reversibility.
- **Dual-File Non-Destructive Exporter**: Verifies separate original and enhanced files on disk with EXIF preservation.

## Running Tests
```bash
gradle :app:testDebugUnitTest
```
