# Tout ce qui fait NEXORA OS, commun à tous les appareils.
PRODUCT_PACKAGES += NexoraLauncher
PRODUCT_PACKAGE_OVERLAYS += vendor/nexora/overlay
PRODUCT_COPY_FILES += \
    vendor/nexora/bootanimation/bootanimation.zip:$(TARGET_COPY_OUT_PRODUCT)/media/bootanimation.zip
PRODUCT_PRODUCT_PROPERTIES += ro.nexora.version=0.1
