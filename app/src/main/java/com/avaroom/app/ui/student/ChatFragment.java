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
            Bundle args = getArguments();
            conversationId = args.getLong("conversation_id", -1L);
            partnerPhone = args.getString("partner_phone", "");
            String partnerName = args.getString("partner_name", "Chủ trọ");
            String roomTitle = args.getString("room_title", "");
            binding.tvChatPartnerName.setText(partnerName);
            binding.tvChatRoomInfo.setText(roomTitle.isEmpty() ? "AVAROOM" : roomTitle);
            binding.etChatInput.setHint("Nhập tin nhắn cho " + partnerName + "...");
            bindRoomBanner(args);
        }

        LandlordMessageAdapter adapter = new LandlordMessageAdapter();
        LinearLayoutManager lm = new LinearLayoutManager(requireContext());
        lm.setStackFromEnd(true);
        binding.rvMessages.setLayoutManager(lm);
        binding.rvMessages.setAdapter(adapter);

        chatHelper = new ChatRoomHelper(this, conversationId, binding.rvMessages, adapter, binding.etChatInput);
        chatHelper.bindCallButton(binding.btnCallChat, partnerPhone);
        chatHelper.bindRoomHeader(view, getArguments(), com.avaroom.app.R.id.action_chat_to_roomDetail);
        chatHelper.bindAttachButton(view.findViewById(com.avaroom.app.R.id.btn_attach_media));
        binding.btnSendChat.setOnClickListener(v -> chatHelper.sendMessage());
    }

    private void bindRoomBanner(@NonNull Bundle args) {
        long roomId = args.getLong("room_id", -1L);
        String roomTitle = args.getString("room_title", "");
        String roomPrice = args.getString("room_price", "");
        String roomArea = args.getString("room_area", "");
        String roomAddress = args.getString("room_address", "");
        String roomThumb = args.getString("room_thumbnail", "");

        if (roomTitle.isEmpty() && roomId <= 0) {
            binding.layoutChatRoomBanner.setVisibility(View.GONE);
            return;
        }
        // Chỉ hiện banner khi có thông tin phòng cơ bản từ RoomDetail
        if (roomPrice.isEmpty() && roomAddress.isEmpty() && roomThumb.isEmpty()) {
            binding.layoutChatRoomBanner.setVisibility(View.GONE);
            return;
        }

        binding.layoutChatRoomBanner.setVisibility(View.VISIBLE);
        binding.tvChatRoomBannerTitle.setText(roomTitle);
        String meta = roomPrice;
        if (!roomArea.isEmpty() && !"N/A".equals(roomArea)) {
            meta = meta.isEmpty() ? roomArea : (meta + " • " + roomArea);
        }
        binding.tvChatRoomBannerMeta.setText(meta);
        binding.tvChatRoomBannerMeta.setVisibility(meta.isEmpty() ? View.GONE : View.VISIBLE);
        binding.tvChatRoomBannerAddress.setText(roomAddress.isEmpty() ? "" : "📍 " + roomAddress);
        binding.tvChatRoomBannerAddress.setVisibility(roomAddress.isEmpty() ? View.GONE : View.VISIBLE);

        if (!roomThumb.isEmpty()) {
            com.bumptech.glide.Glide.with(this)
                    .load(roomThumb)
                    .placeholder(com.avaroom.app.R.drawable.student_img_room_1)
                    .centerCrop()
                    .into(binding.ivChatRoomThumb);
        }

        binding.layoutChatRoomBanner.setOnClickListener(v -> {
            if (roomId <= 0) return;
            Bundle detailArgs = new Bundle();
            detailArgs.putLong("room_id", roomId);
            Navigation.findNavController(v).navigate(com.avaroom.app.R.id.action_chat_to_roomDetail, detailArgs);
        });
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
