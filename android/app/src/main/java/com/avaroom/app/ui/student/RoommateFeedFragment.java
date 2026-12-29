package com.avaroom.app.ui.student;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.avaroom.app.R;
import com.avaroom.app.data.model.response.ApiResponse;
import com.avaroom.app.data.model.response.RoommatePost;
import com.avaroom.app.data.remote.RetrofitClient;
import com.avaroom.app.utils.TokenManager;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class RoommateFeedFragment extends Fragment {

    private final List<RoommatePost> posts = new ArrayList<>();
    private String selectedGender = null;
    private String lastQuery = "";
    private EditText etSearch;
    private TextView chipAll, chipMale, chipFemale, tvEmpty;
    private View progressBar;
    private PostAdapter adapter;
    @Nullable
    private Call<ApiResponse<List<RoommatePost>>> activeCall;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_roommate_feed, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        View btnBack = view.findViewById(R.id.btn_back_roommate_feed);
        if (btnBack != null) btnBack.setOnClickListener(v -> Navigation.findNavController(v).navigateUp());

        etSearch = view.findViewById(R.id.et_search_roommate);
        chipAll = view.findViewById(R.id.chip_gender_all);
        chipMale = view.findViewById(R.id.chip_gender_male);
        chipFemale = view.findViewById(R.id.chip_gender_female);
        progressBar = view.findViewById(R.id.progress_roommate_feed);
        tvEmpty = view.findViewById(R.id.tv_empty_roommate_feed);

        RecyclerView rv = view.findViewById(R.id.rv_roommate_posts);
        rv.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new PostAdapter(posts, new PostAdapter.OnPostClick() {
            @Override
            public void onOpenRoom(RoommatePost post) {
                if (post.getRentedRoomId() > 0 && getView() != null) {
                    Bundle args = new Bundle();
                    args.putLong("room_id", post.getRentedRoomId());
                    Navigation.findNavController(getView()).navigate(R.id.action_roommateFeed_to_roomDetail, args);
                }
            }

            @Override
            public void onChat(RoommatePost post) {
                com.avaroom.app.utils.RoomActionHelper.openChatWithLandlord(
                        RoommateFeedFragment.this,
                        post.getHostUserId(),
                        post.getRentedRoomId(),
                        "Bạn ở ghép",
                        post.getTitle(),
                        R.id.action_roommateFeed_to_chat);
            }
        });
        rv.setAdapter(adapter);

        chipAll.setOnClickListener(v -> selectGender(null));
        chipMale.setOnClickListener(v -> selectGender("MALE"));
        chipFemale.setOnClickListener(v -> selectGender("FEMALE"));
        etSearch.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                loadPosts();
                return true;
            }
            return false;
        });
        etSearch.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(android.text.Editable s) {
                if (s != null && s.toString().trim().isEmpty() && !lastQuery.isEmpty()) {
                    loadPosts();
                }
            }
        });

        loadPosts();
    }

    private void selectGender(@Nullable String gender) {
        selectedGender = gender;
        styleChip(chipAll, gender == null);
        styleChip(chipMale, "MALE".equals(gender));
        styleChip(chipFemale, "FEMALE".equals(gender));
        loadPosts();
    }

    private void styleChip(TextView chip, boolean active) {
        chip.setBackgroundResource(active ? R.drawable.bg_pill_dark : R.drawable.bg_landlord_btn_secondary);
        chip.setTextColor(ContextCompat.getColor(requireContext(), active ? R.color.bg_white : R.color.primary_navy));
    }

    private void loadPosts() {
        if (etSearch == null || progressBar == null || tvEmpty == null) return;
        String token = TokenManager.getToken(requireContext());
        String rawQuery = etSearch.getText() != null ? etSearch.getText().toString().trim() : "";
        lastQuery = rawQuery;
        String query = rawQuery.isEmpty() ? null : rawQuery;

        progressBar.setVisibility(View.VISIBLE);
        tvEmpty.setVisibility(View.GONE);

        if (activeCall != null) {
            activeCall.cancel();
            activeCall = null;
        }
        Call<ApiResponse<List<RoommatePost>>> call = RetrofitClient.getApiService()
                .getRoommatePosts(token, query, selectedGender, null);
        activeCall = call;
        call.enqueue(new Callback<ApiResponse<List<RoommatePost>>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<List<RoommatePost>>> call,
                                           @NonNull Response<ApiResponse<List<RoommatePost>>> response) {
                        if (call != activeCall || !isAdded() || progressBar == null || tvEmpty == null || adapter == null) return;
                        activeCall = null;
                        progressBar.setVisibility(View.GONE);
                        posts.clear();
                        if (response.isSuccessful() && response.body() != null && response.body().getData() != null) {
                            posts.addAll(response.body().getData());
                        }
                        adapter.notifyDataSetChanged();
                        tvEmpty.setVisibility(posts.isEmpty() ? View.VISIBLE : View.GONE);
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<List<RoommatePost>>> call, @NonNull Throwable t) {
                        if (call.isCanceled() || call != activeCall || !isAdded() || progressBar == null || tvEmpty == null) return;
                        activeCall = null;
                        progressBar.setVisibility(View.GONE);
                        tvEmpty.setVisibility(posts.isEmpty() ? View.VISIBLE : View.GONE);
                        Toast.makeText(requireContext(), "Không thể tải danh sách ở ghép", Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private static class PostAdapter extends RecyclerView.Adapter<PostAdapter.VH> {
        interface OnPostClick {
            void onOpenRoom(RoommatePost post);
            void onChat(RoommatePost post);
        }
        private final List<RoommatePost> data;
        private final OnPostClick listener;
        private final NumberFormat nf = NumberFormat.getNumberInstance(new Locale("vi", "VN"));

        PostAdapter(List<RoommatePost> data, OnPostClick listener) {
            this.data = data;
            this.listener = listener;
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_roommate_post, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int pos) {
            RoommatePost p = data.get(pos);
            h.tvTitle.setText(p.getTitle() != null ? p.getTitle() : "Tìm bạn ở ghép");
            h.tvPrice.setText(nf.format(p.getPricePerPerson()) + "đ/người");
            h.tvGender.setText(p.getGenderPreference() != null ? p.getGenderPreference() : "Không yêu cầu");
            h.tvNeeded.setText("Cần " + Math.max(1, p.getNeededCount()) + " bạn");
            h.tvMoveIn.setText(p.getMoveInDate() != null && !p.getMoveInDate().isEmpty() ? p.getMoveInDate() : "Vào ở ngay");
            h.tvDesc.setText(p.getDescription() != null ? p.getDescription() : "");
            h.tvDesc.setVisibility(p.getDescription() != null && !p.getDescription().isEmpty() ? View.VISIBLE : View.GONE);
            h.itemView.setOnClickListener(v -> listener.onOpenRoom(p));
            h.btnChat.setOnClickListener(v -> listener.onChat(p));
        }

        @Override
        public int getItemCount() { return data.size(); }

        static class VH extends RecyclerView.ViewHolder {
            final TextView tvTitle, tvPrice, tvGender, tvNeeded, tvMoveIn, tvDesc, btnChat;
            VH(@NonNull View v) {
                super(v);
                tvTitle = v.findViewById(R.id.tv_rm_title);
                tvPrice = v.findViewById(R.id.tv_rm_price);
                tvGender = v.findViewById(R.id.tv_rm_gender);
                tvNeeded = v.findViewById(R.id.tv_rm_needed);
                tvMoveIn = v.findViewById(R.id.tv_rm_move_in);
                tvDesc = v.findViewById(R.id.tv_rm_desc);
                btnChat = v.findViewById(R.id.btn_rm_chat);
            }
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (activeCall != null) {
            activeCall.cancel();
            activeCall = null;
        }
        etSearch = null;
        chipAll = null;
        chipMale = null;
        chipFemale = null;
        tvEmpty = null;
        progressBar = null;
        adapter = null;
    }
}
