# OneImage3D Human v0.2

[Download Android APK ZIP (10.4 MiB)](https://github.com/FiREDragoN35769/One-image-3d/raw/refs/heads/main/OneImage3D-Human-v0.2-APK.zip) · [Download source ZIP](https://github.com/FiREDragoN35769/One-image-3d/raw/refs/heads/main/OneImage3D-Human-v0.2-source.zip)

Extract the APK ZIP and open OneImage3D-Human.apk on your phone. This is a debug build.

Android 8+ ARM64, package com.nate.oneimage3d.human. Install over Human v0.1 to keep its two verified models. This is separate from OneImage3D v1.6. A fresh installation needs about 96 MB for the models on the phone. Allow at least 250 MB free.

## Use
1. Choose a clear full-body photo of one consenting adult. Automatic framing works best with a simple background.
2. Optionally add a full-body rear view of the same person in a similar pose. The first photo determines the shape. The second contributes colors by matching mesh vertices and takes another inference pass. Replacing the first photo clears the second.
3. Generate and inspect the result from several angles. Turn on clay view to judge contours. Adjust upper-body depth, overall width or crown volume and generate again before exporting a static GLB.
4. The 2048-square texture uses photo samples on visible triangles and estimates missing colors from the mesh neighborhood and height. Turning off photo texture produces a neutral mesh. Images stay on the phone.

## Limits
InstantHMR fits a fixed MHR mesh. Contour enhancement adjusts existing curvature with triangle checks. It cannot recover hidden anatomy, exact facial geometry or a hairstyle. Crown volume expands the upper head. Upper-body adjustment shifts the mesh by height and can also move the arms. Back color is an estimate and the optional view can misalign. The 2K pass adds processing time and memory use.
## Exact model files
Official model card: https://huggingface.co/momolesang/InstantHMR
- https://huggingface.co/momolesang/InstantHMR/resolve/main/instanthmr-medium-fit1.onnx (83,175,072 bytes, SHA-256 `80ade00315dd38a3579c476a809efa3735374c0e127e9334d9cf05f5cf8a5311`)
- https://huggingface.co/momolesang/InstantHMR/resolve/main/mhr-body.onnx (12,676,712 bytes, SHA-256 `eca2224d724f91b9e4f4bd7c86f6eafc74ab59ff0494bfb462e375cd04dac0fb`)

Models must be downloaded from the publisher or imported by the user; neither is bundled here. The medium-fit1 weights are for non-commercial research use under the SAM License. License terms are included under app/src/main/assets/licenses/InstantHMR-SAM.txt. InstantHMR authors: Mohamed Adjel, Kahina Chalabi and Vincent Bonnet, NaturalPad Studio. Original project: https://github.com/Naturalpad-studio/InstantHMR ; research: https://arxiv.org/abs/2611.09195 . MHR and SAM materials: Meta. U²-NetP background segmentation and ONNX Runtime are retained with their existing notices.

## Build
Install JDK 17 or 21, Android SDK API 35 and build-tools 35.0.0. Obtain the official ONNX Runtime Android dependency:
```sh
mkdir -p deps
curl -fL https://repo.maven.apache.org/maven2/com/microsoft/onnxruntime/onnxruntime-android/1.20.0/onnxruntime-android-1.20.0.aar -o deps/onnxruntime-android-1.20.0.aar
ANDROID_SDK_ROOT="$HOME/Android/Sdk" ./build-apk.sh
```
The old custom SDK_TOOLS layout is also supported. To update a prior installation, use the same signing keystore; otherwise Android will not accept the update.


## Verification
Synthetic test using the real Java ONNX models passed, including independent contour change, 18,439 vertices, 36,874 triangles and GLB header and length validation. Combined test adjustments moved vertices up to 61.49 mm. Separate color fusion and width tests passed. Android device behavior remains untested.
