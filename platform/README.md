# AetherOS platform edition
Full Android-derived OS source integration, separate from the experimental bare-metal kernel and Android shell. Upstream LineageOS branch lineage-23.2 (Android 16 QPR2); goldfish ARM64 emulator phone product with Lineage full-phone configuration. This is an initial product configuration, not a compiled ROM. The inherited product and release selection were inspected in upstream repositories, but the combination must be validated by a full source build. Source licenses remain with upstream authors; preserve notices and comply with redistribution terms. No proprietary Google apps included by this configuration.

## Build on dedicated Linux infrastructure
Install repo, Git LFS and the official Android/Lineage build dependencies. Reserve at least 400 GiB free storage and substantial RAM (64 GiB recommended). Run `bash platform/build.sh /absolute/path/to/aether-source`. Script syncs upstream, records a pinned manifest, installs the product overlay and requests an emulator image package. Do not use a normal hosted Actions runner for a full platform checkout. Output is for the goldfish virtual device, not a Redmi flash image; do not flash it.

## Host compatibility
An Android emulator backend implementing goldfish/ranchu is required; iDroid's XNU compatibility layer cannot run this image. Hardware virtualization availability on the Redmi is unknown. Software emulation may be slow. Validate the guest on a supported desktop emulator first, then address Android-host integration. No host APK generated here.

## UI
Future modifications belong in Launcher3/Trebuchet, SystemUI, framework resource overlays and native apps. The existing Android shell is not the system UI and is not installed by this product.
