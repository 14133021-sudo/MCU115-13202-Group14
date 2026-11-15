package com.example.homeworkthreadhandleran

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import com.example.homeworkthreadhandleran.databinding.FragProgressBinding

class ProgressFragment : Fragment() {

    private var _binding: FragProgressBinding? = null
    private val binding get() = _binding!!
    private val viewModel: WorkViewModel by activityViewModels()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragProgressBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        viewModel.workState.observe(viewLifecycleOwner) { state ->
            when (state) {
                WorkViewModel.WorkState.PREPARING -> {
                    binding.tvProgressStatus.text = "準備中..."
                    binding.progressBarCircular.progress = 0
                    binding.tvProgressPercent.text = "0%"
                }
                WorkViewModel.WorkState.RUNNING -> {
                    val currentProgress = viewModel.progress.value ?: 0
                    binding.tvProgressStatus.text = "背景工作中 ($currentProgress%)"
                }
                WorkViewModel.WorkState.FINISHED -> {
                    binding.tvProgressStatus.text = "背景工作結束"
                    binding.progressBarCircular.progress = 100
                    binding.tvProgressPercent.text = "100%"
                }
                WorkViewModel.WorkState.CANCELED -> {
                    binding.tvProgressStatus.text = "Canceled"
                }
            }
        }

        viewModel.progress.observe(viewLifecycleOwner) { progress ->
            binding.progressBarCircular.progress = progress
            binding.tvProgressPercent.text = "$progress%"
            if (viewModel.workState.value == WorkViewModel.WorkState.RUNNING) {
                binding.tvProgressStatus.text = "背景工作中 ($progress%)"
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
