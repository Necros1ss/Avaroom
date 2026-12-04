package com.avaroom.app.ui.student;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.avaroom.app.R;
import com.avaroom.app.databinding.FragmentChatListBinding;
import com.avaroom.app.ui.landlord.LandlordConversationAdapter;
import com.avaroom.app.utils.ChatListHelper;
import com.avaroom.app.utils.RoomActionHelper;
import java.util.Map;

public class ChatListFragment extends Fragment {

    private FragmentChatListBinding binding;
    private ChatListHelper listHelper;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentChatListBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        LandlordConversationAdapter adapter = new LandlordConversationAdapter(this::openConversation);
        binding.rvConversations.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvConversations.setAdapter(adapter);

        listHelper = new ChatListHelper(this, adapter, binding.progressChatList, binding.tvEmptyChatList);

        binding.etSearchChat.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (listHelper != null) listHelper.setSearchQuery(s.toString());
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        binding.btnNotificationChatList.setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.action_chatList_to_notifications));

        binding.btnProfileChatList.setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.action_chatList_to_ekyc));
    }

    @Override
    public void onResume() {
        super.onResume();
        if (listHelper != null) listHelper.onResume();
    }

    @Override
    public void onPause() {
        super.onPause();
        if (listHelper != null) listHelper.onPause();
    }

    private void openConversation(Map<String, Object> conv) {
        RoomActionHelper.openConversation(this, conv, R.id.action_chatList_to_chat, "Chủ trọ");
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (listHelper != null) listHelper.onDestroyView();
        listHelper = null;
        binding = null;
    }
}
