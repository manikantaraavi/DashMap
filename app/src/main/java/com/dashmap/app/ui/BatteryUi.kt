package com.dashmap.app.ui

/** Battery saver, and whether Android leaves the app out of battery optimization: with it in, Android may stop the map with the screen off. */
data class BatteryUi(val saverOn: Boolean = false, val exempt: Boolean = true)
