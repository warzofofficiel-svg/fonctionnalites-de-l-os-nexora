# Première cible : Cuttlefish, le téléphone virtuel officiel d'AOSP. Aucun appareil réel à risquer.
$(call inherit-product, device/google/cuttlefish/vsoc_x86_64_only/phone/aosp_cf.mk)
$(call inherit-product, vendor/nexora/nexora.mk)
PRODUCT_NAME := nexora_cf_x86_64
PRODUCT_DEVICE := vsoc_x86_64_only
PRODUCT_BRAND := NEXORA
PRODUCT_MODEL := NEXORA OS (Cuttlefish)
PRODUCT_MANUFACTURER := NEXORA
