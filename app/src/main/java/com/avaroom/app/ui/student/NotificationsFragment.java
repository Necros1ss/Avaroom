package com.avaroom.app.ui.student;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import com.avaroom.app.databinding.FragmentNotificationsBinding;
import com.avaroom.app.utils.NotificationUiHelper.NotificationScreenController;

public class NotificationsFragment extends Fragment {

    private FragmentNotificationsBinding binding;
    private NotificationScreenController controller;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentNotificationsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        binding.btnBackNotif.setOnClickListener(v -> Navigation.findNavController(v).navigateUp());

        controller = new NotificationScreenController(
                this,
                binding.rvNotifications,
                binding.swipeRefreshNotif,
                binding.progressNotif,
                binding.layoutEmptyNotif,
                binding.layoutErrorNotif,
                binding.tvErrorNotif,
                binding.btnRetryNotif,
                binding.btnMarkAllRead
        );

        setupFilters();
    }

    private void setupFilters() {
        TextView[] allChips = {
                binding.chipNotifAll,
                binding.chipNotifUnread,
                binding.chipNotifAppointment,
                binding.chipNotifChat,
                binding.chipNotifSystem
        };
        binding.chipNotifAll.setOnClickListener(v -> {
            NotificationScreenController.updateChipSelection(binding.chipNotifAll, allChips);
            controller.applyFilter(null, null);
        });
        binding.chipNotifUnread.setOnClickListener(v -> {
            NotificationScreenController.updateChipSelection(binding.chipNotifUnread, allChips);
            controller.applyFilter(Boolean.FALSE, null);
        });
        binding.chipNotifAppointment.setOnClickListener(v -> {
            NotificationScreenController.updateChipSelection(binding.chipNotifAppointment, allChips);
            controller.applyFilter(null, "APPOINTMENT");
        });
        binding.chipNotifChat.setOnClickListener(v -> {
            NotificationScreenController.updateChipSelection(binding.chipNotifChat, allChips);
            controller.applyFilter(null, "CHAT_MESSAGE");
        });
        binding.chipNotifSystem.setOnClickListener(v -> {
            NotificationScreenController.updateChipSelection(binding.chipNotifSystem, allChips);
            controller.applyFilter(null, "SYSTEM_ALERT");
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        if (controller != null) {
            controller.loadNotifications(true);
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        controller = null;
        binding = null;
    }
}
