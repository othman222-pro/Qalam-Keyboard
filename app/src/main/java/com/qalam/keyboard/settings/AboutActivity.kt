package com.qalam.keyboard.settings

import android.os.Bundle
import com.qalam.keyboard.BuildConfig
import com.qalam.keyboard.R

class AboutActivity : BaseSettingsActivity() {
    override fun getScreenTitle(): String = getString(R.string.title_about)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        addInfoCard(
            title = "${getString(R.string.app_name)} — ${getString(R.string.about_version, BuildConfig.VERSION_NAME)}",
            body = getString(R.string.about_description)
        )
        addInfoCard(
            title = getString(R.string.about_licenses_title),
            body = getString(R.string.about_licenses_body)
        )
        addInfoCard(
            title = getString(R.string.about_compat_title),
            body = getString(R.string.about_compat_body)
        )
    }
}
