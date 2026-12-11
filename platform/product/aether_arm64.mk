# SPDX-License-Identifier: Apache-2.0
# Inherit the full ARM64 Android emulator phone product.
$(call inherit-product, device/generic/goldfish/64bitonly/product/sdk_phone64_arm64.mk)
$(call inherit-product, vendor/lineage/config/common_full_phone.mk)
PRODUCT_NAME := aether_arm64
PRODUCT_BRAND := Aether
PRODUCT_MODEL := AetherOS Virtual Phone
PRODUCT_MANUFACTURER := Aether
PRODUCT_SYSTEM_DEFAULT_PROPERTIES += ro.aether.platform.version=1.0
