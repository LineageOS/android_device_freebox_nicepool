#
# SPDX-FileCopyrightText: The LineageOS Project
# SPDX-License-Identifier: Apache-2.0
#

## Bluetooth
ifneq ($(BOARD_HAVE_BLUETOOTH_RTK_TV),true)
PRODUCT_PACKAGES += \
    libbt-vendor

$(call soong_config_set,brcm_libbt,bdroid_buildcfg_include_dir,$(LOCAL_PATH)/bluetooth/include)
$(call soong_config_set,brcm_libbt,custom_bt_config,//$(LOCAL_PATH):vnd_nicepool.txt)
else # RTK
include hardware/realtek/rtkbt/rtkbt.mk
PRODUCT_VENDOR_PROPERTIES += \
    bluetooth.profile.a2dp.sink.enabled=false \
    bluetooth.profile.avrcp.controller.enabled=false \
    bluetooth.profile.hfp.hf.enabled=false \
    bluetooth.profile.map.client.enabled=false \
    bluetooth.profile.map.server.enabled=true \
    bluetooth.profile.pan.panu.enabled=false \
    bluetooth.profile.pbap.client.enabled=false
endif

## Codecs
PRODUCT_COPY_FILES += \
    device/amlogic/g12-common/configs/media/media_codecs_amlogic_audio_ddp.xml:$(TARGET_COPY_OUT_VENDOR)/etc/media_codecs_amlogic_audio_ddp.xml \
    device/amlogic/g12-common/configs/media/media_codecs_amlogic_audio_dtshd.xml:$(TARGET_COPY_OUT_VENDOR)/etc/media_codecs_amlogic_audio_dtshd.xml

## DRM
PRODUCT_PACKAGES += \
    liboemcrypto_shim \
    libsecmem_shim

## Gatekeeper
TARGET_SHIPS_GATEKEEPER_TA := false

## Init
PRODUCT_PACKAGES += \
    init.amlogic.target.rc \
    init.amlogic.wifi_buildin.rc \
    init.nicepool.usb.rc \
    init.recovery.nicepool.rc

## Keylayout (IR)
PRODUCT_COPY_FILES += \
    $(LOCAL_PATH)/keylayout/Vendor_0001_Product_0001.kl:$(TARGET_COPY_OUT_VENDOR)/usr/keylayout/Vendor_0001_Product_0001.kl

## Keymaster
PRODUCT_PACKAGES += \
    android.hardware.keymaster@4.1-service

## Netflix
PRODUCT_PACKAGES += \
    NetflixConfig \
    NicepoolNetflixConfigOverlay

## LineageSDK Overlay
PRODUCT_PACKAGES += \
    LineageSDKOverlayTarget

## Soong Namespaces
PRODUCT_SOONG_NAMESPACES += \
    $(LOCAL_PATH) \
    device/amlogic/g12-common/compat/drm

ifneq ($(BOARD_HAVE_BLUETOOTH_RTK_TV),true)
PRODUCT_SOONG_NAMESPACES += \
    hardware/broadcom/libbt
endif

## Wi-Fi
ifneq ($(BOARD_HAVE_BLUETOOTH_RTK_TV),true)
PRODUCT_VENDOR_PROPERTIES += \
    vendor.wifi_name=bcm
else
include hardware/realtek/wlan/wlan.mk
PRODUCT_VENDOR_PROPERTIES += \
    vendor.wifi_name=rtl
endif

## Inherit from the common tree product makefile
$(call inherit-product, device/amlogic/g12-common/g12.mk)

## Inherit from the proprietary files makefile
$(call inherit-product, vendor/freebox/nicepool/nicepool-vendor.mk)
