package com.avaroom.app.utils;

import android.app.AlertDialog;
import android.content.Context;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.avaroom.app.R;
import com.avaroom.app.data.model.response.ApiResponse;
import com.avaroom.app.data.model.response.DeleteNotificationData;
import com.avaroom.app.data.model.response.NotificationItem;
import com.avaroom.app.data.model.response.NotificationPagination;
import com.avaroom.app.data.model.response.NotificationsData;
import com.avaroom.app.data.model.response.ReadAllNotificationsData;
import com.avaroom.app.data.model.response.UnreadCountData;
import com.avaroom.app.data.remote.RetrofitClient;
import com.avaroom.app.ui.common.NotificationsAdapter;

import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Helper dùng chung cho cả STUDENT và LANDLORD:
 * - Cập nhật badge số thông báo chưa đọc (GET /api/notifications/unread-count)
 * - Điều phối danh sách thông báo, phân trang, lọc, đánh dấu đã đọc, đọc tất cả và xóa
 */
public final class NotificationUiHelper {

    private NotificationUiHelper() {}

    /** Cập nhật badge số lượng thông báo chưa đọc trên icon chuông. */
    public static void refreshUnreadBadge(@NonNull Context context, @Nullable TextView badgeView) {
        if (badgeView == null) return;
        String token = TokenManager.getToken(context);
        if (token == null || token.isEmpty()) {
            badgeView.setVisibility(View.GONE);
            return;
        }
        RetrofitClient.getApiService().getUnreadNotificationCount(token)
                .enqueue(new Callback<ApiResponse<UnreadCountData>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<UnreadCountData>> call,
                                           @NonNull Response<ApiResponse<UnreadCountData>> response) {
                        if (response.isSuccessful() && response.body() != null
                                && response.body().isSuccess() && response.body().getData() != null) {
                            int count = response.body().getData().getUnreadCount();
                            if (count > 0) {
                                badgeView.setText(count > 99 ? "99+" : String.valueOf(count));
                                badgeView.setVisibility(View.VISIBLE);
                            } else {
                                badgeView.setVisibility(View.GONE);
                            }
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<UnreadCountData>> call, @NonNull Throwable t) {}
                });
    }

    public static final class NotificationScreenController implements NotificationsAdapter.OnNotificationActionListener {

        private static final int PAGE_SIZE = 20;

        private final Fragment fragment;
        private final RecyclerView recyclerView;
        @Nullable private final SwipeRefreshLayout swipeRefresh;
        @Nullable private final View progressView;
        @Nullable private final View emptyView;
        @Nullable private final View errorView;
        @Nullable private final TextView tvErrorMessage;
        @Nullable private final TextView btnMarkAllRead;
        private final NotificationsAdapter adapter;

        private int currentPage = 1;
        private boolean hasMore = false;
        private boolean isLoading = false;
        @Nullable private Boolean filterIsRead = null;
        @Nullable private String filterType = null;

        public NotificationScreenController(@NonNull Fragment fragment,
                                            @NonNull RecyclerView recyclerView,
                                            @Nullable SwipeRefreshLayout swipeRefresh,
                                            @Nullable View progressView,
                                            @Nullable View emptyView,
                                            @Nullable View errorView,
                                            @Nullable TextView tvErrorMessage,
                                            @Nullable View btnRetry,
                                            @Nullable TextView btnMarkAllRead) {
            this.fragment = fragment;
            this.recyclerView = recyclerView;
            this.swipeRefresh = swipeRefresh;
            this.progressView = progressView;
            this.emptyView = emptyView;
            this.errorView = errorView;
            this.tvErrorMessage = tvErrorMessage;
            this.btnMarkAllRead = btnMarkAllRead;

            this.adapter = new NotificationsAdapter(this);
            LinearLayoutManager lm = new LinearLayoutManager(fragment.requireContext());
            this.recyclerView.setLayoutManager(lm);
            this.recyclerView.setAdapter(adapter);

            this.recyclerView.addOnScrollListener(new RecyclerView.OnScrollListener() {
                @Override
                public void onScrolled(@NonNull RecyclerView rv, int dx, int dy) {
                    if (dy <= 0 || isLoading || !hasMore) return;
                    int lastVisible = lm.findLastVisibleItemPosition();
                    if (lastVisible >= adapter.getItemCount() - 3) {
                        loadNotifications(false);
                    }
                }
            });

            if (this.swipeRefresh != null) {
                this.swipeRefresh.setOnRefreshListener(() -> loadNotifications(true));
            }
            if (btnRetry != null) {
                btnRetry.setOnClickListener(v -> loadNotifications(true));
            }
            if (this.btnMarkAllRead != null) {
                this.btnMarkAllRead.setOnClickListener(v -> markAllAsRead());
            }
        }

        public void applyFilter(@Nullable Boolean isRead, @Nullable String type) {
            this.filterIsRead = isRead;
            this.filterType = type;
            loadNotifications(true);
        }

        public static void updateChipSelection(@NonNull TextView selectedChip, @NonNull TextView... allChips) {
            Context ctx = selectedChip.getContext();
            int activeText = ctx.getColor(R.color.bg_white);
            int inactiveText = ctx.getColor(R.color.text_primary);
            for (TextView chip : allChips) {
                if (chip == null) continue;
                boolean active = chip == selectedChip;
                chip.setBackgroundResource(active ? R.drawable.bg_button_primary : R.drawable.bg_chip_pill);
                chip.setTextColor(active ? activeText : inactiveText);
            }
        }

        public void loadNotifications(boolean reset) {
            if (!fragment.isAdded() || isLoading) return;
            String token = TokenManager.getToken(fragment.requireContext());
            if (token == null || token.isEmpty()) {
                showError("Vui lòng đăng nhập để xem thông báo");
                return;
            }

            isLoading = true;
            if (reset) {
                currentPage = 1;
                hasMore = false;
                if (adapter.getItemCount() == 0 && progressView != null) {
                    progressView.setVisibility(View.VISIBLE);
                }
                if (emptyView != null) emptyView.setVisibility(View.GONE);
                if (errorView != null) errorView.setVisibility(View.GONE);
            }

            RetrofitClient.getApiService()
                    .getNotifications(token, currentPage, PAGE_SIZE, filterIsRead, filterType)
                    .enqueue(new Callback<ApiResponse<NotificationsData>>() {
                        @Override
                        public void onResponse(@NonNull Call<ApiResponse<NotificationsData>> call,
                                               @NonNull Response<ApiResponse<NotificationsData>> response) {
                            isLoading = false;
                            if (!fragment.isAdded()) return;
                            stopIndicators();

                            if (response.isSuccessful() && response.body() != null
                                    && response.body().isSuccess() && response.body().getData() != null) {
                                NotificationsData data = response.body().getData();
                                List<NotificationItem> list = data.getNotifications();
                                if (reset) {
                                    adapter.setItems(list);
                                } else {
                                    adapter.appendItems(list);
                                }
                                NotificationPagination pageInfo = data.getPagination();
                                hasMore = pageInfo != null && pageInfo.isHasMore();
                                currentPage++;

                                if (btnMarkAllRead != null) {
                                    btnMarkAllRead.setAlpha(data.getUnreadCount() > 0 ? 1.0f : 0.45f);
                                }
                                syncEmptyState();
                            } else {
                                String msg = "Không thể tải thông báo (" + response.code() + ")";
                                if (adapter.getItemCount() == 0) showError(msg);
                                else Toast.makeText(fragment.requireContext(), msg, Toast.LENGTH_SHORT).show();
                            }
                        }

                        @Override
                        public void onFailure(@NonNull Call<ApiResponse<NotificationsData>> call, @NonNull Throwable t) {
                            isLoading = false;
                            if (!fragment.isAdded()) return;
                            stopIndicators();
                            String msg = "Lỗi kết nối: " + t.getMessage();
                            if (adapter.getItemCount() == 0) showError(msg);
                            else Toast.makeText(fragment.requireContext(), msg, Toast.LENGTH_SHORT).show();
                        }
                    });
        }

        @Override
        public void onNotificationClick(@NonNull NotificationItem item) {
            if (!fragment.isAdded() || item.isRead()) return;
            String token = TokenManager.getToken(fragment.requireContext());
            if (token == null) return;

            RetrofitClient.getApiService().markNotificationAsRead(token, item.getId())
                    .enqueue(new Callback<ApiResponse<NotificationItem>>() {
                        @Override
                        public void onResponse(@NonNull Call<ApiResponse<NotificationItem>> call,
                                               @NonNull Response<ApiResponse<NotificationItem>> response) {
                            if (!fragment.isAdded()) return;
                            if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                                NotificationItem updated = response.body().getData();
                                adapter.markItemRead(item.getId(), updated != null ? updated.getReadAt() : null);
                                if (Boolean.FALSE.equals(filterIsRead)) {
                                    loadNotifications(true);
                                }
                            } else {
                                Toast.makeText(fragment.requireContext(),
                                        "Không thể đánh dấu đã đọc (" + response.code() + ")",
                                        Toast.LENGTH_SHORT).show();
                            }
                        }

                        @Override
                        public void onFailure(@NonNull Call<ApiResponse<NotificationItem>> call, @NonNull Throwable t) {
                            if (!fragment.isAdded()) return;
                            Toast.makeText(fragment.requireContext(),
                                    "Lỗi kết nối: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                        }
                    });
        }

        public void markAllAsRead() {
            if (!fragment.isAdded()) return;
            String token = TokenManager.getToken(fragment.requireContext());
            if (token == null) return;

            RetrofitClient.getApiService().markAllNotificationsAsRead(token)
                    .enqueue(new Callback<ApiResponse<ReadAllNotificationsData>>() {
                        @Override
                        public void onResponse(@NonNull Call<ApiResponse<ReadAllNotificationsData>> call,
                                               @NonNull Response<ApiResponse<ReadAllNotificationsData>> response) {
                            if (!fragment.isAdded()) return;
                            if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                                int updated = response.body().getData() != null
                                        ? response.body().getData().getUpdatedCount() : 0;
                                adapter.markAllRead();
                                loadNotifications(true);
                                Toast.makeText(fragment.requireContext(),
                                        updated > 0 ? "Đã đánh dấu đọc " + updated + " thông báo" : "Tất cả thông báo đã được đọc",
                                        Toast.LENGTH_SHORT).show();
                            } else {
                                Toast.makeText(fragment.requireContext(),
                                        "Không thể cập nhật (" + response.code() + ")",
                                        Toast.LENGTH_SHORT).show();
                            }
                        }

                        @Override
                        public void onFailure(@NonNull Call<ApiResponse<ReadAllNotificationsData>> call, @NonNull Throwable t) {
                            if (!fragment.isAdded()) return;
                            Toast.makeText(fragment.requireContext(),
                                    "Lỗi kết nối: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                        }
                    });
        }

        @Override
        public void onDeleteClick(@NonNull NotificationItem item) {
            if (!fragment.isAdded()) return;
            new AlertDialog.Builder(fragment.requireContext())
                    .setTitle("Xóa thông báo")
                    .setMessage("Bạn có chắc muốn xóa thông báo này?")
                    .setPositiveButton("Xóa", (d, w) -> executeDelete(item))
                    .setNegativeButton("Hủy", null)
                    .show();
        }

        private void executeDelete(@NonNull NotificationItem item) {
            if (!fragment.isAdded()) return;
            String token = TokenManager.getToken(fragment.requireContext());
            if (token == null) return;

            RetrofitClient.getApiService().deleteNotification(token, item.getId())
                    .enqueue(new Callback<ApiResponse<DeleteNotificationData>>() {
                        @Override
                        public void onResponse(@NonNull Call<ApiResponse<DeleteNotificationData>> call,
                                               @NonNull Response<ApiResponse<DeleteNotificationData>> response) {
                            if (!fragment.isAdded()) return;
                            if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                                adapter.removeItem(item.getId());
                                loadNotifications(true);
                                Toast.makeText(fragment.requireContext(), "Đã xóa thông báo", Toast.LENGTH_SHORT).show();
                            } else {
                                Toast.makeText(fragment.requireContext(),
                                        "Không thể xóa thông báo (" + response.code() + ")",
                                        Toast.LENGTH_SHORT).show();
                            }
                        }

                        @Override
                        public void onFailure(@NonNull Call<ApiResponse<DeleteNotificationData>> call, @NonNull Throwable t) {
                            if (!fragment.isAdded()) return;
                            Toast.makeText(fragment.requireContext(),
                                    "Lỗi kết nối: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                        }
                    });
        }

        private void stopIndicators() {
            if (progressView != null) progressView.setVisibility(View.GONE);
            if (swipeRefresh != null) swipeRefresh.setRefreshing(false);
        }

        private void syncEmptyState() {
            boolean empty = adapter.getItemCount() == 0;
            recyclerView.setVisibility(empty ? View.GONE : View.VISIBLE);
            if (emptyView != null) emptyView.setVisibility(empty ? View.VISIBLE : View.GONE);
            if (errorView != null) errorView.setVisibility(View.GONE);
        }

        private void showError(@NonNull String msg) {
            recyclerView.setVisibility(View.GONE);
            if (emptyView != null) emptyView.setVisibility(View.GONE);
            if (errorView != null) errorView.setVisibility(View.VISIBLE);
            if (tvErrorMessage != null) tvErrorMessage.setText(msg);
        }
    }
}
