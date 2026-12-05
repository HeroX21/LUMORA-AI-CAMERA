# Camera Engine & Hardware Capabilities — LUMORA AI CAMERA

## 1. Hardware Capability Querying (`CameraCapabilitiesRepository`)
Never assuming identical Android camera hardware, Lumora inspects `CameraManager.getCameraCharacteristics(id)` at startup:
- **Maximum Resolution**: Sorts `SCALER_STREAM_CONFIGURATION_MAP.getOutputSizes(ImageFormat.JPEG)` by pixel area so captures use the highest practical sensor resolution rather than preview dimensions.
- **RAW / DNG Detection**: Checks `CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_RAW`.
- **Ultra HDR Detection**: On Android 14+ (API 34+), checks `ImageFormat.JPEG_R` output support.
- **AE Compensation & Zoom**: Reads `CONTROL_AE_COMPENSATION_RANGE`, `CONTROL_AE_COMPENSATION_STEP`, and `SCALER_AVAILABLE_MAX_DIGITAL_ZOOM`.

## 2. CameraX Capture Pipeline (`CameraXCaptureManager`)
- Uses `ResolutionSelector` with `ResolutionStrategy.HIGHEST_AVAILABLE_STRATEGY` and `ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY`.
- Supports interactive tap-to-focus via `PreviewView.meteringPointFactory` and `FocusMeteringAction.FLAG_AF | FLAG_AE`.
- Provides a deterministic high-resolution optical reference frame fallback when running on virtualized/headless test containers without a physical camera feed.
