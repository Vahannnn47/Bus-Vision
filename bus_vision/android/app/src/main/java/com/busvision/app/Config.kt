package com.busvision.app

object Config {
    // Android emulator -> your computer's localhost.
    // Real phone on the same Wi-Fi: "http://<your-PC-LAN-IP>:8000/"
    // Backend running in Colab/cloud: the public https URL (must end with "/")
    const val BASE_URL = "http://10.0.2.2:8000/"

    // Trip notifications fire this many times faster than real time (demo mode). Use 1f for real time.
    const val DEMO_SPEEDUP = 30f
}
