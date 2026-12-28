package com.avaroom.app.ui.landlord;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import com.avaroom.app.R;
import com.avaroom.app.utils.NotificationUiHelper.NotificationScreenController;

public class LandlordNotificationsFragment extends Fragment {

    private NotificationScreenController controller;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_landlord_notifications, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        View btnBack = view.findViewById(R.id.btn_back_landlord_notif);
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> Navigation.findNavController(v).navigateUp());
        }

        RecyclerView rv = view.findViewById(R.id.rv_landlord_notifications);
        SwipeRefreshLayout swipeRefresh = view.findViewById(R.id.swipe_refresh_landlord_notif);
        View progressView = view.findViewById(R.id.progress_landlord_notif);
        View emptyView = view.findViewById(R.id.layout_empty_landlord_notif);
        View errorView = view.findViewById(R.id.layout_error_landlord_notif);
        TextView tvError = view.findViewById(R.id.tv_error_landlord_notif);
        View btnRetry = view.findViewById(R.id.btn_retry_landlord_notif);
        TextView btnMarkAll = view.findViewById(R.id.btn_mark_all_read_landlord);

        controller = new NotificationScreenController(
                this, rv, swipeRefresh, progressView, emptyView, errorView, tvError, btnRetry, btnMarkAll);

        setupFilters(view);
    }

    private void setupFilters(@NonNull View view) {
        TextView chipAll = view.findViewById(R.id.chip_landlord_all);
        TextView chipUnread = view.findViewById(R.id.chip_landlord_unread);
        TextView chipAppt = view.findViewById(R.id.chip_landlord_appointment);
        TextView chipRoom = view.findViewById(R.id.chip_landlord_room);
        TextView chipChat = view.findViewById(R.id.chip_landlord_chat);
        TextView[] allChips = {chipAll, chipUnread, chipAppt, chipRoom, chipChat};

        if (chipAll != null) {
            chipAll.setOnClickListener(v -> {
                NotificationScreenController.updateChipSelection(chipAll, allChips);
                controller.applyFilter(null, null);
            });
        }
        if (chipUnread != null) {
            chipUnread.setOnClickListener(v -> {
                NotificationScreenController.updateChipSelection(chipUnread, allChips);
                controller.applyFilter(Boolean.FALSE, null);
            });
        }
        if (chipAppt != null) {
            chipAppt.setOnClickListener(v -> {
                NotificationScreenController.updateChipSelection(chipAppt, allChips);
                controller.applyFilter(null, "APPOINTMENT");
            });
        }
        if (chipRoom != null) {
            chipRoom.setOnClickListener(v -> {
                NotificationScreenController.updateChipSelection(chipRoom, allChips);
                controller.applyFilter(null, "ROOM_APPROVAL");
            });
        }
        if (chipChat != null) {
            chipChat.setOnClickListener(v -> {
                NotificationScreenController.updateChipSelection(chipChat, allChips);
                controller.applyFilter(null, "CHAT_MESSAGE");
            });
        }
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
    }
}
