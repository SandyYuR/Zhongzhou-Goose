/*
 * SPDX-License-Identifier: LGPL-2.1-or-later
 * SPDX-FileCopyrightText: Copyright 2021-2023 Fcitx5 for Android Contributors
 */
package org.fcitx.fcitx5.android.ui.setup

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.fcitx.fcitx5.android.FcitxApplication
import org.fcitx.fcitx5.android.R
import org.fcitx.fcitx5.android.core.engine.RimeEngineStore
import org.fcitx.fcitx5.android.daemon.FcitxDaemon
import org.fcitx.fcitx5.android.databinding.FragmentSetupBinding
import org.fcitx.fcitx5.android.utils.AppUtil
import org.fcitx.fcitx5.android.utils.serializable
import timber.log.Timber
import java.util.UUID

class SetupFragment : Fragment() {

    private var binding: FragmentSetupBinding? = null
    private var guideJob: Job? = null

    private val page: SetupPage by lazy { requireArguments().serializable(PAGE)!! }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val pageBinding = FragmentSetupBinding.inflate(inflater, container, false)
        binding = pageBinding
        pageBinding.pageIcon.setImageResource(when (page) {
            SetupPage.Enable -> R.drawable.ic_brand_goose
            SetupPage.Select -> R.drawable.ic_baseline_check_circle_24
        })
        sync()
        return pageBinding.root
    }

    override fun onResume() {
        super.onResume()
        sync()
    }

    override fun onPause() {
        stopGuide()
        super.onPause()
    }

    // called on window focus changed
    fun sync() {
        if (binding == null) return
        val done = page.isDone()
        // Optional scheme setup belongs to the completed selection page only. It never
        // participates in SetupPage.hasUndonePage() or the reminder notification.
        val canOffer = page == SetupPage.Select && isResumed && done && SetupPage.Enable.isDone() &&
            !FcitxApplication.getInstance().isDirectBootMode
        if (canOffer && guideJob?.isActive == true) return
        stopGuide()
        showPage(done)
        if (canOffer) observeSchemes()
    }

    private fun showPage(done: Boolean, offer: SetupSchemeGuide? = null) {
        val binding = binding ?: return
        val context = requireContext()
        with(binding) {
            actionButton.isVisible = !done || offer != null
            completionCard.isVisible = done && offer == null
            schemeOptions.isVisible = offer != null
            schemeOptions.removeAllViews()
            if (offer == null) {
                pageTitle.text = page.getButtonText(context)
                hintText.text = page.getHintText(context)
                actionButton.text = page.getButtonText(context)
                actionButton.setOnClickListener { page.getButtonAction(context) }
            } else {
                pageTitle.setText(R.string.setup_add_scheme)
                hintText.text = getString(R.string.setup_scheme_enabled, AppUtil.appLabel(context), getString(offer.hint))
                val primary = offer.sources.first()
                actionButton.setText(primary.label)
                actionButton.setOnClickListener { primary.open(context) }
                val style = com.google.android.material.R.attr.materialButtonOutlinedStyle
                for (source in offer.sources.drop(1)) {
                    schemeOptions.addView(MaterialButton(context, null, style).apply {
                        setText(source.label)
                        isAllCaps = false
                        setOnClickListener { source.open(context) }
                    })
                }
            }
        }
    }

    private fun observeSchemes() {
        val app = requireContext().applicationContext
        guideJob = viewLifecycleOwner.lifecycleScope.launch {
            val name = "SetupSchemes-" + UUID.randomUUID()
            try {
                val connection = FcitxDaemon.connect(name)
                val revisions = connection.runOnReady { schemeConfigurationRevision } ?: flowOf(0L)
                revisions.collectLatest {
                    val offer = connection.runOnReady {
                        if (rimeSchemaMenu().entries.isNotEmpty()) return@runOnReady null
                        val selector = getAddonSubConfig("rime", "schema-selector")
                        val state = withContext(Dispatchers.IO) { RimeEngineStore.repository(app).state() }
                        SetupSchemeGuide.from(selector, state, engineUsesBuiltinEvo)
                    }
                    showPage(done = true, offer = offer)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Timber.w(error, "Could not read schemes during input method setup")
                showPage(done = true)
            } finally {
                FcitxDaemon.disconnect(name)
            }
        }
    }

    private fun stopGuide() {
        guideJob?.cancel()
        guideJob = null
    }

    override fun onDestroyView() {
        binding = null
        super.onDestroyView()
    }

    companion object {
        const val PAGE = "page"
    }

}
