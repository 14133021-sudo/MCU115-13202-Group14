/*
 * Copyright 2019 Google Inc. All Rights Reserved.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing, software
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
 */
package com.google.mlkit.samples.nl.translate.kotlin

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.AdapterView.OnItemSelectedListener
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import android.widget.ToggleButton
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.google.mlkit.samples.nl.translate.R
import java.util.Locale

/***
 * Fragment view for handling translations
 */
class TranslateFragment : Fragment() {

  private var textToSpeech: TextToSpeech? = null
  private var pendingSrcTextView: TextInputEditText? = null
  private var pendingViewModel: TranslateViewModel? = null

  private val speechInputLauncher = registerForActivityResult(
    ActivityResultContracts.StartActivityForResult()
  ) { result ->
    if (result.resultCode == Activity.RESULT_OK && result.data != null) {
      val spokenTexts = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
      val spokenText = spokenTexts?.getOrNull(0)
      if (!spokenText.isNullOrEmpty()) {
        pendingSrcTextView?.setText(spokenText)
        pendingViewModel?.sourceText?.value = spokenText
      }
    }
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    setHasOptionsMenu(false)
    textToSpeech = TextToSpeech(requireContext()) { status ->
      if (status == TextToSpeech.SUCCESS) {
        textToSpeech?.language = Locale.getDefault()
      }
    }
  }

  override fun onCreateView(
    inflater: LayoutInflater,
    container: ViewGroup?,
    savedInstanceState: Bundle?,
  ): View? {
    return inflater.inflate(R.layout.translate_fragment, container, false)
  }

  @SuppressLint("ClickableViewAccessibility")
  override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
    super.onViewCreated(view, savedInstanceState)
    val switchButton = view.findViewById<Button>(R.id.buttonSwitchLang)
    val sourceSyncButton = view.findViewById<ToggleButton>(R.id.buttonSyncSource)
    val targetSyncButton = view.findViewById<ToggleButton>(R.id.buttonSyncTarget)
    val micButton = view.findViewById<MaterialButton>(R.id.buttonMic)
    val speakButton = view.findViewById<MaterialButton>(R.id.buttonSpeak)
    val srcTextView: TextInputEditText = view.findViewById(R.id.sourceText)
    val targetTextView = view.findViewById<TextView>(R.id.targetText)
    val downloadedModelsTextView = view.findViewById<TextView>(R.id.downloadedModels)
    val sourceLangSelector = view.findViewById<Spinner>(R.id.sourceLangSelector)
    val targetLangSelector = view.findViewById<Spinner>(R.id.targetLangSelector)

    val viewModel = ViewModelProvider(this)[TranslateViewModel::class.java]
    pendingSrcTextView = srcTextView
    pendingViewModel = viewModel

    // Get available language list and set up source and target language spinners
    // with default selections.
    val adapter = ArrayAdapter(
      requireContext(),
      android.R.layout.simple_spinner_dropdown_item, viewModel.availableLanguages
    )
    sourceLangSelector.adapter = adapter
    targetLangSelector.adapter = adapter
    sourceLangSelector.setSelection(adapter.getPosition(TranslateViewModel.Language("en")))
    targetLangSelector.setSelection(adapter.getPosition(TranslateViewModel.Language("es")))
    sourceLangSelector.onItemSelectedListener = object : OnItemSelectedListener {
      override fun onItemSelected(
        parent: AdapterView<*>?,
        view: View?,
        position: Int,
        id: Long,
      ) {
        setProgressText(targetTextView)
        viewModel.sourceLang.value = adapter.getItem(position)
      }

      override fun onNothingSelected(parent: AdapterView<*>?) {
        targetTextView.text = ""
      }
    }
    targetLangSelector.onItemSelectedListener = object : OnItemSelectedListener {
      override fun onItemSelected(
        parent: AdapterView<*>?,
        view: View?,
        position: Int,
        id: Long,
      ) {
        setProgressText(targetTextView)
        viewModel.targetLang.value = adapter.getItem(position)
      }

      override fun onNothingSelected(parent: AdapterView<*>?) {
        targetTextView.text = ""
      }
    }
    switchButton.setOnClickListener {
      val targetText = targetTextView.text.toString()
      setProgressText(targetTextView)
      val sourceLangPosition = sourceLangSelector.selectedItemPosition
      sourceLangSelector.setSelection(targetLangSelector.selectedItemPosition)
      targetLangSelector.setSelection(sourceLangPosition)

      // Also update srcTextView with targetText
      srcTextView.setText(targetText)
      viewModel.sourceText.value = targetText
    }

    // Voice Input (Speech Recognition)
    micButton?.setOnClickListener {
      val selectedLang = adapter.getItem(sourceLangSelector.selectedItemPosition)
      val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        if (selectedLang != null) {
          putExtra(RecognizerIntent.EXTRA_LANGUAGE, selectedLang.code)
        }
        putExtra(RecognizerIntent.EXTRA_PROMPT, getString(R.string.speech_input_hint))
      }
      try {
        speechInputLauncher.launch(intent)
      } catch (e: Exception) {
        Toast.makeText(requireContext(), R.string.speech_not_supported, Toast.LENGTH_SHORT).show()
      }
    }

    // Voice Output (Text-to-Speech)
    speakButton?.setOnClickListener {
      val textToSpeak = targetTextView.text.toString()
      val targetLang = adapter.getItem(targetLangSelector.selectedItemPosition)
      if (textToSpeak.isNotEmpty() && textToSpeak != getString(R.string.translate_progress)) {
        if (targetLang != null) {
          val locale = Locale(targetLang.code)
          val result = textToSpeech?.setLanguage(locale)
          if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            Toast.makeText(requireContext(), R.string.tts_not_supported, Toast.LENGTH_SHORT).show()
          } else {
            textToSpeech?.speak(textToSpeak, TextToSpeech.QUEUE_FLUSH, null, "TTS_TRANSLATION")
          }
        }
      }
    }

    // Set up toggle buttons to delete or download remote models locally.
    sourceSyncButton.setOnCheckedChangeListener { _, isChecked ->
      val language = adapter.getItem(sourceLangSelector.selectedItemPosition)
      if (isChecked) {
        viewModel.downloadLanguage(language!!)
      } else {
        viewModel.deleteLanguage(language!!)
      }
    }
    targetSyncButton.setOnCheckedChangeListener { _, isChecked ->
      val language = adapter.getItem(targetLangSelector.selectedItemPosition)
      if (isChecked) {
        viewModel.downloadLanguage(language!!)
      } else {
        viewModel.deleteLanguage(language!!)
      }
    }

    // Translate input text as it is typed
    srcTextView.addTextChangedListener(object : TextWatcher {
      override fun beforeTextChanged(s: CharSequence, start: Int, count: Int, after: Int) {}
      override fun onTextChanged(s: CharSequence, start: Int, before: Int, count: Int) {}
      override fun afterTextChanged(s: Editable) {
        setProgressText(targetTextView)
        viewModel.sourceText.postValue(s.toString())
      }
    })
    viewModel.translatedText.observe(
      viewLifecycleOwner
    ) { resultOrError ->
      if (resultOrError.error != null) {
        srcTextView.error = resultOrError.error!!.localizedMessage
      } else {
        targetTextView.text = resultOrError.result
      }
    }

    // Update sync toggle button states based on downloaded models list.
    viewModel.availableModels.observe(
      viewLifecycleOwner
    ) { translateRemoteModels ->
      val output = requireContext().getString(
        R.string.downloaded_models_label,
        translateRemoteModels
      )
      downloadedModelsTextView.text = output

      sourceSyncButton.isChecked = !viewModel.requiresModelDownload(
        adapter.getItem(sourceLangSelector.selectedItemPosition)!!,
        translateRemoteModels)
      targetSyncButton.isChecked = !viewModel.requiresModelDownload(
        adapter.getItem(targetLangSelector.selectedItemPosition)!!,
        translateRemoteModels)
    }
  }

  private fun setProgressText(tv: TextView) {
    tv.text = requireContext().getString(R.string.translate_progress)
  }

  override fun onDestroy() {
    textToSpeech?.stop()
    textToSpeech?.shutdown()
    super.onDestroy()
  }

  companion object {
    fun newInstance(): TranslateFragment {
      return TranslateFragment()
    }
  }
}
