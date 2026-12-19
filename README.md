# OneImage3D Human v0.8

[Download Android APK ZIP (10.4 MiB)](https://github.com/FiREDragoN35769/One-image-3d/raw/refs/heads/main/OneImage3D-Human-v0.8-APK.zip) · [Download source ZIP](https://github.com/FiREDragoN35769/One-image-3d/raw/refs/heads/main/OneImage3D-Human-v0.8-source.zip)

Extract the APK ZIP and open OneImage3D-Human-v0.8.apk on your phone. This is a debug build.

Android 8+ ARM64, package com.nate.oneimage3d.human. Install over Human v0.7 to keep its two verified models. This is separate from OneImage3D v1.6. A fresh installation needs about 96 MB for the models on the phone. Allow at least 250 MB free.

## Use
1. Choose a clear full-body photo of one consenting adult. Automatic framing works best with a simple background.
2. Add a full-length rear photo of the same standing person. Leave space between hands and hips. Replacing either image clears the generated preview. Replacing the front image clears the rear photo too.
3. Leave **Round chest contours** enabled. After generation look for **round fit** in the statistics. This fits a rounded arc to each side after subdivision. It estimates depth and can be less accurate for rotated poses or obscured torsos. Disable the checkbox and regenerate to compare with v0.7. Generate with **Fit hips to back photo** and **Build 3D hair from back photo** enabled. Look for **hip fit** and **3D hair** in the preview statistics. Switch to clay view to inspect the geometry and rotate to the side.
4. Adjust **Rear depth adjustment** and generate again if needed. The default adds about 18 mm at peak before width compensation and triangle checks. The profile defaults are 80% posture correction, 32 mm chest projection and 24 mm abdominal reduction. These are adjustable estimates for standing figures. Chest spacing per side defaults to 11 mm and Lower chest curve defaults to 16 mm. Center chest texture samples the front image farther outward according to the actual spacing applied, so markings move toward the front of each curved surface. It defaults to 130% and has no effect with zero spacing. Set spacing and lower curve to zero for the v0.4 contour. Projection and lower curve now use wider contours with local triangle subdivision. Turn off rounding and set all six to zero to reproduce the v0.3 profile. Generate again after changing controls. Triangle checks may reduce an adjustment.
5. For an unclothed adult figure, start with **Center crease depth** at 70%, **Center crease length** at 90% and **Rear indentation** at 60%, then regenerate. Depth and rear indentation start at zero. Length only changes the center crease when depth is above zero. The local surface refinement adds a crease and a separate shallow indentation. These are estimated external contours only. The mesh stays closed. No extra model is required.
6. Export GLB. When detected, Hair is a separate mesh from Body. Images stay on the phone.

## Limits
The first photo sets the pose. The rear silhouette guides hip width. Depth is estimated, and the fit can be skipped if the mask is unclear. Hair detection compares crown and torso colors and fits a closed shell to the visible width and length. It works best with contrasting, loose hair on a plain background. Short hair, similar colors, hats and clothing can confuse it. Individual strands and hidden surfaces are estimated. Hair can intersect the shoulders. The model is static. Both views contribute to the 2K texture when enabled.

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
Desktop tests cover profile direction and lower body preservation, projection, geometry, two-view color blending, hair connectivity, low-contrast fallback and GLB output with and without photo texture. The synthetic fixture in tests/PartsTest.java uses no personal photos. Device testing is pending.
