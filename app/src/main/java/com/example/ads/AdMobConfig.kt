package com.example.ads

/**
 * Konfigurasi ID Google AdMob untuk VelvetChat.
 *
 * Memisahkan Test Ad ID dan Production Ad ID agar mudah diubah kapan saja.
 */
object AdMobConfig {
    /**
     * Mode testing: set ke true untuk menggunakan ID test Google AdMob.
     * Ubah ke false ketika siap merilis dengan ID produksi asli.
     */
    const val USE_TEST_ADS = true

    // ID Iklan Test Resmi Google AdMob
    const val TEST_APP_ID = "ca-app-pub-3940256099942544~3347511713"
    const val TEST_REWARDED_AD_UNIT_ID = "ca-app-pub-3940256099942544/5224354917"

    // ID Iklan Produksi VelvetChat (Milik Developer)
    const val PROD_APP_ID = "ca-app-pub-5894285025215346~3903466733"
    const val PROD_REWARDED_AD_UNIT_ID = "ca-app-pub-5894285025215346/9842189128"

    /**
     * Ad Unit ID yang digunakan untuk Rewarded Video Ad (+15 Energi).
     */
    val rewardedAdUnitId: String
        get() = if (USE_TEST_ADS) TEST_REWARDED_AD_UNIT_ID else PROD_REWARDED_AD_UNIT_ID

    const val REWARDED_ENERGY_REWARD = 15
}
