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

package com.google.mlkit.samples.nl.translate.java;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.speech.RecognizerIntent;
import android.speech.tts.TextToSpeech;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.ToggleButton;
import androidx.activity.result.ActivityResult;
import androidx.activity.result.ActivityResultCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Observer;
import androidx.lifecycle.ViewModelProvider;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.mlkit.samples.nl.translate.R;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/***
 * Fragment view for handling translations
 */
public class TranslateFragment extends Fragment {

  private TextToSpeech textToSpeech;
  private TextInputEditText pendingSrcTextView;
  private TranslateViewModel pendingViewModel;

  private final ActivityResultLauncher<Intent> speechInputLauncher =
      registerForActivityResult(
          new ActivityResultContracts.StartActivityForResult(),
          new ActivityResultCallback<ActivityResult>() {
            @Override
            public void onActivityResult(ActivityResult result) {
              if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                ArrayList<String> spokenTexts =
                    result.getData().getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
                if (spokenTexts != null && !spokenTexts.isEmpty()) {
                  String spokenText = spokenTexts.get(0);
                  if (pendingSrcTextView != null) {
                    pendingSrcTextView.setText(spokenText);
                  }
                  if (pendingViewModel != null) {
                    pendingViewModel.sourceText.setValue(spokenText);
                  }
                }
              }
            }
          });

  public static TranslateFragment newInstance() {
    return new TranslateFragment();
  }

  @Override
  public void onCreate(@Nullable Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    setHasOptionsMenu(false);
    textToSpeech =
        new TextToSpeech(
            requireContext(),
            new TextToSpeech.OnInitListener() {
              @Override
              public void onInit(int status) {
                if (status == TextToSpeech.SUCCESS) {
                  textToSpeech.setLanguage(Locale.getDefault());
                }
              }
            });
  }

  @Nullable
  @Override
  public View onCreateView(
      @NonNull LayoutInflater inflater,
      @Nullable ViewGroup container,
      @Nullable Bundle savedInstanceState) {
    return inflater.inflate(R.layout.translate_fragment, container, false);
  }

  @SuppressLint("ClickableViewAccessibility")
  @Override
  public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
    super.onViewCreated(view, savedInstanceState);
    final Button switchButton = view.findViewById(R.id.buttonSwitchLang);
    final ToggleButton sourceSyncButton = view.findViewById(R.id.buttonSyncSource);
    final ToggleButton targetSyncButton = view.findViewById(R.id.buttonSyncTarget);
    final MaterialButton micButton = view.findViewById(R.id.buttonMic);
    final MaterialButton speakButton = view.findViewById(R.id.buttonSpeak);
    final TextInputEditText srcTextView = view.findViewById(R.id.sourceText);
    final TextView targetTextView = view.findViewById(R.id.targetText);
    final TextView downloadedModelsTextView = view.findViewById(R.id.downloadedModels);
    final Spinner sourceLangSelector = view.findViewById(R.id.sourceLangSelector);
    final Spinner targetLangSelector = view.findViewById(R.id.targetLangSelector);

    final TranslateViewModel viewModel =
        new ViewModelProvider(this).get(TranslateViewModel.class);
    pendingSrcTextView = srcTextView;
    pendingViewModel = viewModel;

    // Get available language list and set up source and target language spinners
    // with default selections.
    final ArrayAdapter<TranslateViewModel.Language> adapter =
        new ArrayAdapter<>(
            requireContext(),
            android.R.layout.simple_spinner_dropdown_item,
            viewModel.getAvailableLanguages());
    sourceLangSelector.setAdapter(adapter);
    targetLangSelector.setAdapter(adapter);
    sourceLangSelector.setSelection(adapter.getPosition(new TranslateViewModel.Language("en")));
    targetLangSelector.setSelection(adapter.getPosition(new TranslateViewModel.Language("es")));
    sourceLangSelector.setOnItemSelectedListener(
        new AdapterView.OnItemSelectedListener() {
          @Override
          public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
            setProgressText(targetTextView);
            viewModel.sourceLang.setValue(adapter.getItem(position));
          }

          @Override
          public void onNothingSelected(AdapterView<?> parent) {
            targetTextView.setText("");
          }
        });
    targetLangSelector.setOnItemSelectedListener(
        new AdapterView.OnItemSelectedListener() {
          @Override
          public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
            setProgressText(targetTextView);
            viewModel.targetLang.setValue(adapter.getItem(position));
          }

          @Override
          public void onNothingSelected(AdapterView<?> parent) {
            targetTextView.setText("");
          }
        });

    switchButton.setOnClickListener(
        new View.OnClickListener() {
          @Override
          public void onClick(View v) {
            String targetText = targetTextView.getText().toString();
            setProgressText(targetTextView);
            int sourceLangPosition = sourceLangSelector.getSelectedItemPosition();
            sourceLangSelector.setSelection(targetLangSelector.getSelectedItemPosition());
            targetLangSelector.setSelection(sourceLangPosition);

            // Also update srcTextView with targetText
            srcTextView.setText(targetText);
            viewModel.sourceText.setValue(targetText);
          }
        });

    // Voice Input (Speech Recognition)
    if (micButton != null) {
      micButton.setOnClickListener(
          new View.OnClickListener() {
            @Override
            public void onClick(View v) {
              TranslateViewModel.Language selectedLang =
                  adapter.getItem(sourceLangSelector.getSelectedItemPosition());
              Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
              intent.putExtra(
                  RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                  RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
              if (selectedLang != null) {
                intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, selectedLang.getCode());
              }
              intent.putExtra(
                  RecognizerIntent.EXTRA_PROMPT, getString(R.string.speech_input_hint));
              try {
                speechInputLauncher.launch(intent);
              } catch (Exception e) {
                Toast.makeText(requireContext(), R.string.speech_not_supported, Toast.LENGTH_SHORT)
                    .show();
              }
            }
          });
    }

    // Voice Output (Text-to-Speech)
    if (speakButton != null) {
      speakButton.setOnClickListener(
          new View.OnClickListener() {
            @Override
            public void onClick(View v) {
              String textToSpeak = targetTextView.getText().toString();
              TranslateViewModel.Language targetLang =
                  adapter.getItem(targetLangSelector.getSelectedItemPosition());
              if (!textToSpeak.isEmpty()
                  && !textToSpeak.equals(getString(R.string.translate_progress))) {
                if (targetLang != null && textToSpeech != null) {
                  Locale locale = new Locale(targetLang.getCode());
                  int result = textToSpeech.setLanguage(locale);
                  if (result == TextToSpeech.LANG_MISSING_DATA
                      || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                    Toast.makeText(
                            requireContext(), R.string.tts_not_supported, Toast.LENGTH_SHORT)
                        .show();
                  } else {
                    textToSpeech.speak(
                        textToSpeak, TextToSpeech.QUEUE_FLUSH, null, "TTS_TRANSLATION");
                  }
                }
              }
            }
          });
    }

    // Set up toggle buttons to delete or download remote models locally.
    sourceSyncButton.setOnCheckedChangeListener(
        new CompoundButton.OnCheckedChangeListener() {
          @Override
          public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
            TranslateViewModel.Language language =
                adapter.getItem(sourceLangSelector.getSelectedItemPosition());
            if (isChecked) {
              viewModel.downloadLanguage(language);
            } else {
              viewModel.deleteLanguage(language);
            }
          }
        });
    targetSyncButton.setOnCheckedChangeListener(
        new CompoundButton.OnCheckedChangeListener() {
          @Override
          public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
            TranslateViewModel.Language language =
                adapter.getItem(targetLangSelector.getSelectedItemPosition());
            if (isChecked) {
              viewModel.downloadLanguage(language);
            } else {
              viewModel.deleteLanguage(language);
            }
          }
        });

    // Translate input text as it is typed
    srcTextView.addTextChangedListener(
        new TextWatcher() {
          @Override
          public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

          @Override
          public void onTextChanged(CharSequence s, int start, int before, int count) {}

          @Override
          public void afterTextChanged(Editable s) {
            setProgressText(targetTextView);
            viewModel.sourceText.postValue(s.toString());
          }
        });
    viewModel.translatedText.observe(
        getViewLifecycleOwner(),
        new Observer<TranslateViewModel.ResultOrError>() {
          @Override
          public void onChanged(TranslateViewModel.ResultOrError resultOrError) {
            if (resultOrError.error != null) {
              srcTextView.setError(resultOrError.error.getLocalizedMessage());
            } else {
              targetTextView.setText(resultOrError.result);
            }
          }
        });

    // Update sync toggle button states based on downloaded models list.
    viewModel.availableModels.observe(
        getViewLifecycleOwner(),
        new Observer<List<String>>() {
          @Override
          public void onChanged(@Nullable List<String> translateRemoteModels) {
            String output =
                requireContext()
                    .getString(R.string.downloaded_models_label, translateRemoteModels);
            downloadedModelsTextView.setText(output);

            sourceSyncButton.setChecked(
                !viewModel.requiresModelDownload(
                    adapter.getItem(sourceLangSelector.getSelectedItemPosition()),
                    translateRemoteModels));
            targetSyncButton.setChecked(
                !viewModel.requiresModelDownload(
                    adapter.getItem(targetLangSelector.getSelectedItemPosition()),
                    translateRemoteModels));
          }
        });
  }

  private void setProgressText(TextView tv) {
    tv.setText(requireContext().getString(R.string.translate_progress));
  }

  @Override
  public void onDestroy() {
    if (textToSpeech != null) {
      textToSpeech.stop();
      textToSpeech.shutdown();
    }
    super.onDestroy();
  }
}
