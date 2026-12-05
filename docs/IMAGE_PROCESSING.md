# Natural Pro Image Processing Engine — LUMORA AI CAMERA

## 17-Stage Deterministic Pipeline (`ImageEnhancementEngine`)

1. **Decode Original Photograph** (`LumoraImageDecoder`)
2. **Correct EXIF Image Orientation** (`ExifInterface` rotation matrix normalization)
3. **Read Source Color Profile & EXIF Metadata** (`sRGB` / wide gamut, ISO, shutter speed, aperture)
4. **Convert into Normalized Linear/Working RGB Space**
5. **White-Balance & Exposure Correction** (`WhiteBalanceProcessor`, `ExposureProcessor`)
6. **Highlight Recovery** (`-25%` default target using smooth shoulder mask above `luma > 0.42`)
7. **Shadow Detail Lift** (`+18%` default target with deep-shadow neutral desaturation guard)
8. **Adaptive Filmic S-Curve Tone Mapping** (`ToneMappingProcessor`, `+8%` default contrast)
9. **Selective Color Grading** (`ColorGradingProcessor`: deep emerald foliage greens `+12%`, clean azure sky blues `+8%`, adaptive vibrance `+10%`, restrained global saturation `+3%`)
10. **Facial & Chromatic Skin-Tone Protection** (`SkinProtectionProcessor`: combines on-device `FaceDetector` bounding boxes with RGB/YCbCr chromatic skin masks to prevent orange casts and oversaturation)
11. **Local Microcontrast Enhancement** (`SpatialDetailProcessor` 3×3 neighborhood detail separation with halo suppression)
12. **Controlled Luminance Noise Reduction** (`+8%` default target smoothing low-amplitude sensor noise while preserving structural edges)
13. **Detail-Preserving Unsharp Mask Sharpening** (`+12%` default target with 72% skin-region attenuation to avoid plastic or harsh skin pores)
14. **Export Color Space Conversion**
15. **High-Quality JPEG Encoding**
16. **EXIF Metadata Preservation** (`ImageStorageExporter`)
17. **Separate Non-Destructive File Save**

## Tiled Memory Management
High-resolution bitmaps are processed in horizontal tiles (`256` rows per tile with 1-row top/bottom overlap for seamless 3×3 spatial operators), avoiding multiple simultaneous full-resolution intermediate allocations.
