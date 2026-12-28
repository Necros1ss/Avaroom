package com.avaroom.app.ui.landlord;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.avaroom.app.R;
import com.avaroom.app.utils.ChatRoomHelper;

public class LandlordChatFragment extends Fragment {

    private ChatRoomHelper chatHelper;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_landlord_chat, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        View btnBack = view.findViewById(R.id.btn_back_landlord_chat);
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> Navigation.findNavController(v).navigateUp());
        }

        long conversationId = -1L;
        String partnerPhone = "";
        TextView tvPartner = view.findViewById(R.id.tv_chat_partner_name);
        TextView tvRoom = view.findViewById(R.id.tv_chat_room_info);
        if (getArguments() != null) {
            conversationId = getArguments().getLong("conversation_id", -1L);
            partnerPhone = getArguments().getString("partner_phone", "");
            if (tvPartner != null) tvPartner.setText(getArguments().getString("partner_name", "Sinh viên"));
            if (tvRoom != null) tvRoom.setText(getArguments().getString("room_title", ""));
        }

        RecyclerView rvMessages = view.findViewById(R.id.rv_landlord_messages);
        EditText etMsg = view.findViewById(R.id.et_landlord_msg);
        View btnSend = view.findViewById(R.id.btn_send_landlord_chat);
        View btnCall = view.findViewById(R.id.btn_call_landlord_chat);

        LandlordMessageAdapter adapter = new LandlordMessageAdapter();
        LinearLayoutManager lm = new LinearLayoutManager(requireContext());
        lm.setStackFromEnd(true);
        rvMessages.setLayoutManager(lm);
        rvMessages.setAdapter(adapter);

        chatHelper = new ChatRoomHelper(this, conversationId, rvMessages, adapter, etMsg);
        chatHelper.bindCallButton(btnCall, partnerPhone);
        chatHelper.bindRoomHeader(view, getArguments(), 0);
        chatHelper.bindAttachButton(view.findViewById(R.id.btn_attach_media));
        if (tvRoom != null) tvRoom.setText("Hội thoại phòng trọ");
        if (btnSend != null) {
            btnSend.setOnClickListener(v -> chatHelper.sendMessage());
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        if (chatHelper != null) chatHelper.onResume();
    }

    @Override
    public void onPause() {
        super.onPause();
        if (chatHelper != null) chatHelper.onPause();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (chatHelper != null) chatHelper.onDestroyView();
        chatHelper = null;
    }
}
