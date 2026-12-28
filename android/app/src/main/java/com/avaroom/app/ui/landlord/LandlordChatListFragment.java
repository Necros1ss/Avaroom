package com.avaroom.app.ui.landlord;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.avaroom.app.R;
import com.avaroom.app.utils.ChatListHelper;
import com.avaroom.app.utils.RoomActionHelper;
import java.util.Map;

public class LandlordChatListFragment extends Fragment {

    private ChatListHelper listHelper;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_landlord_chat_list, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        View btnBack = view.findViewById(R.id.btn_back_landlord_chat_list);
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> Navigation.findNavController(v).navigateUp());
        }

        View progressChatList = view.findViewById(R.id.progress_chat_list);
        View tvEmptyChatList = view.findViewById(R.id.tv_empty_chat_list);
        RecyclerView rvConversations = view.findViewById(R.id.rv_landlord_conversations);

        LandlordConversationAdapter adapter = new LandlordConversationAdapter(this::openConversation);
        rvConversations.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvConversations.setAdapter(adapter);

        listHelper = new ChatListHelper(this, adapter, progressChatList, tvEmptyChatList);

        EditText etSearch = view.findViewById(R.id.et_search_chat);
        if (etSearch != null) {
            etSearch.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                    if (listHelper != null) listHelper.setSearchQuery(s.toString());
                }
                @Override public void afterTextChanged(Editable s) {}
            });
        }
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

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (listHelper != null) listHelper.onDestroyView();
        listHelper = null;
    }

    private void openConversation(Map<String, Object> conv) {
        RoomActionHelper.openConversation(this, conv, R.id.action_chatList_to_chat, "Sinh viên");
    }
}
