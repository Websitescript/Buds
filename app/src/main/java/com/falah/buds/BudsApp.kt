package com.falah.buds

import android.app.Application

class BudsApp : Application() {
    override fun onCreate() { super.onCreate(); EarbudsRepo.init(this) }
}
