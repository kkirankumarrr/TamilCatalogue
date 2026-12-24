package com.kkirankumarrr.tamilcatalogue

import android.app.AlertDialog
import android.content.Context
import android.text.InputType
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.lagradost.cloudstream3.plugins.CloudstreamPlugin
import com.lagradost.cloudstream3.plugins.Plugin

@CloudstreamPlugin
class TamilCataloguePlugin : Plugin() {
    override fun load(context: Context) {
        val tracker = TasteTracker(context)
        registerMainAPI(TamilCatalogueProvider(tracker))

        openSettings = { ctx ->
            showSettingsDialog(ctx, tracker)
        }
    }

    private fun showSettingsDialog(context: Context, tracker: TasteTracker) {
        val pad = (20 * context.resources.displayMetrics.density).toInt()
        val layout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad / 2, pad, pad / 2)
        }

        val keyLabel = TextView(context).apply {
            text = "TMDB API Key (v3) — get a free key at themoviedb.org/settings/api"
            setPadding(0, 0, 0, pad / 3)
        }
        val keyInput = EditText(context).apply {
            hint = "Paste your TMDB v3 API key"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            setText(tracker.tmdbApiKey)
        }

        val englishCheck = CheckBox(context).apply {
            text = "Include English rows on Home screen"
            isChecked = tracker.includeEnglish
        }

        val personalizedCheck = CheckBox(context).apply {
            text = "Show personalized rows based on what I view"
            isChecked = tracker.showPersonalized
        }

        val delegateLinksCheck = CheckBox(context).apply {
            text = "Pull links from my installed CloudStream providers"
            isChecked = tracker.delegateLinks
        }

        val providersLabel = TextView(context).apply {
            text = "Preferred providers (optional, comma-separated; leave blank for all)"
            setPadding(0, pad / 3, 0, 0)
        }
        val providersInput = EditText(context).apply {
            hint = "e.g. ProviderA, ProviderB"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            setText(tracker.preferredProviders)
        }

        val summaryText = TextView(context).apply {
            text = "\n${tracker.getSummary()}"
            textSize = 13f
        }

        layout.addView(keyLabel)
        layout.addView(keyInput)
        layout.addView(englishCheck)
        layout.addView(personalizedCheck)
        layout.addView(delegateLinksCheck)
        layout.addView(providersLabel)
        layout.addView(providersInput)
        layout.addView(summaryText)

        AlertDialog.Builder(context)
            .setTitle("Tamil Catalogue Settings")
            .setView(layout)
            .setPositiveButton("Save") { _, _ ->
                tracker.tmdbApiKey = keyInput.text?.toString().orEmpty()
                tracker.includeEnglish = englishCheck.isChecked
                tracker.showPersonalized = personalizedCheck.isChecked
                tracker.delegateLinks = delegateLinksCheck.isChecked
                tracker.preferredProviders = providersInput.text?.toString().orEmpty()
                Toast.makeText(context, "Saved! Pull to refresh Home screen.", Toast.LENGTH_SHORT).show()
            }
            .setNeutralButton("Clear History") { _, _ ->
                tracker.clearHistory()
                Toast.makeText(context, "Viewing taste history cleared.", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
}
