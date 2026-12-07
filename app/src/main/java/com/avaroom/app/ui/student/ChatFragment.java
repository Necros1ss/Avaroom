package com.avaroom.app.ui.student;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.avaroom.app.databinding.FragmentChatBinding;
import com.avaroom.app.ui.landlord.LandlordMessageAdapter;
import com.avaroom.app.utils.ChatRoomHelper;

public class ChatFragment extends Fragment {

    private FragmentChatBinding binding;
    private ChatRoomHelper chatHelper;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentChatBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        binding.btnBackChat.setOnClickListener(v -> Navigation.findNavController(v).navigateUp());

        long conversationId = -1L;
        String partnerPhone = "";
        if (getArguments() != null) {
            conversationId = getArguments().getLong("conversation_id", -1L);
            partnerPhone = getArguments().getString("partner_phone", "");
            String partnerName = getArguments().getString("partner_name", "Chủ trọ");
            String roomTitle = getArguments().getString("room_title", "");
            binding.tvChatPartnerName.setText(partnerName);
            binding.tvChatRoomInfo.setText(roomTitle.isEmpty() ? "AVAROOM" : roomTitle);
            binding.etChatInput.setHint("Nhập tin nhắn cho " + partnerName + "...");
        }

        LandlordMessageAdapter adapter = new LandlordMessageAdapter();
        LinearLayoutManager lm = new LinearLayoutManager(requireContext());
        lm.setStackFromEnd(true);
        binding.rvMessages.setLayoutManager(lm);
        binding.rvMessages.setAdapter(adapter);

        chatHelper = new ChatRoomHelper(this, conversationId, binding.rvMessages, adapter, binding.etChatInput);
        chatHelper.bindCallButton(binding.btnCallChat, partnerPhone);
        binding.btnSendChat.setOnClickListener(v -> chatHelper.sendMessage());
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
        binding = null;
    }
}
