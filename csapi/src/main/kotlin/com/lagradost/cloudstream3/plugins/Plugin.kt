package com.lagradost.cloudstream3.plugins

import com.lagradost.cloudstream3.MainAPI

interface Plugin {
    fun load(context: Any)
    fun getMainApi(): MainAPI
    val name: String
}