package com.avaroom.app.ui.student;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.avaroom.app.R;
import com.avaroom.app.data.model.response.ApiResponse;
import com.avaroom.app.data.remote.RetrofitClient;
import com.avaroom.app.databinding.FragmentChatListBinding;
import com.avaroom.app.ui.landlord.LandlordConversationAdapter;
import com.avaroom.app.utils.TokenManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ChatListFragment extends Fragment {

    private FragmentChatListBinding binding;
    private LandlordConversationAdapter adapter;
    private final List<Map<String, Object>> allConversations = new ArrayList<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentChatListBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        adapter = new LandlordConversationAdapter(this::openConversation);
        binding.rvConversations.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvConversations.setAdapter(adapter);

        binding.etSearchChat.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                filterConversations(s.toString().trim().toLowerCase());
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
        fetchConversations();
    }

    private void fetchConversations() {
        String token = TokenManager.getToken(requireContext());
        if (token == null) return;

        binding.progressChatList.setVisibility(View.VISIBLE);
        RetrofitClient.getApiService().getConversations(token, 1, 50)
                .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                    @Override
                    @SuppressWarnings("unchecked")
                    public void onResponse(@NonNull Call<ApiResponse<Map<String, Object>>> call,
                                           @NonNull Response<ApiResponse<Map<String, Object>>> response) {
                        if (!isAdded() || binding == null) return;
                        binding.progressChatList.setVisibility(View.GONE);
                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()
                                && response.body().getData() != null) {
                            Object raw = response.body().getData().get("conversations");
                            allConversations.clear();
                            if (raw instanceof List) {
                                allConversations.addAll((List<Map<String, Object>>) raw);
                            }
                            adapter.setItems(allConversations);
                            binding.tvEmptyChatList.setVisibility(allConversations.isEmpty() ? View.VISIBLE : View.GONE);
                        } else {
                            Toast.makeText(requireContext(), "Không thể tải hội thoại (" + response.code() + ")", Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<Map<String, Object>>> call, @NonNull Throwable t) {
                        if (!isAdded() || binding == null) return;
                        binding.progressChatList.setVisibility(View.GONE);
                        Toast.makeText(requireContext(), "Lỗi kết nối: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    @SuppressWarnings("unchecked")
    private void filterConversations(String q) {
        if (q.isEmpty()) {
            adapter.setItems(allConversations);
            return;
        }
        List<Map<String, Object>> filtered = new ArrayList<>();
        for (Map<String, Object> conv : allConversations) {
            Map<String, Object> partner = conv.get("partner") instanceof Map ? (Map<String, Object>) conv.get("partner") : null;
            String name = partner != null && partner.get("full_name") != null
                    ? String.valueOf(partner.get("full_name")).toLowerCase() : "";
            if (name.contains(q)) filtered.add(conv);
        }
        adapter.setItems(filtered);
    }

    @SuppressWarnings("unchecked")
    private void openConversation(Map<String, Object> conv) {
        if (getView() == null) return;
        long id = conv.get("id") instanceof Number ? ((Number) conv.get("id")).longValue() : -1L;
        if (id <= 0) return;

        Map<String, Object> partner = conv.get("partner") instanceof Map ? (Map<String, Object>) conv.get("partner") : null;
        Map<String, Object> room = conv.get("room") instanceof Map ? (Map<String, Object>) conv.get("room") : null;

        Bundle args = new Bundle();
        args.putLong("conversation_id", id);
        args.putString("partner_name", partner != null && partner.get("full_name") != null ? String.valueOf(partner.get("full_name")) : "Chủ trọ");
        args.putString("room_title", room != null && room.get("title") != null ? String.valueOf(room.get("title")) : "");
        Navigation.findNavController(getView()).navigate(R.id.action_chatList_to_chat, args);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
