# batuta-desktop-api

Platform-neutral Java contracts for desktop automation. This module deliberately contains no native operating-system integration and has no dependency on the browser API.

## Responsibilities

- Desktop provider discovery and capability description.
- Desktop session lifecycle.
- Application, window and accessibility-control descriptors.
- Semantic control actions and explicit pointer/keyboard input contracts.
- Structured observations and geometry value types.

## Interaction model

Prefer accessibility-backed semantic operations. Pointer coordinates and screenshots are explicit capabilities and fallbacks. Providers report supported operations through `DesktopCapabilities`; callers must not assume universal support.

## Provider boundary

Native implementations belong in separate modules (for example `batuta-desktop-macos`). No AWT, JNI, JNA, OS-specific class or native library belongs in this API module.

## Build

```bash
mvn -pl batuta-desktop-api -am verify
```
