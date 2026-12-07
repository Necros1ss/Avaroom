package com.avaroom.app.data.model.response;

import java.util.Map;

public class AuthResponse {
    private UserData user;
    private TokenData tokens;
    public UserData getUser() { return user; }
    public TokenData getTokens() { return tokens; }
    public static class UserData {
        private long id;
        private String email;
        private String full_name;
        private String phone_number;
        private String avatar_url;
        private String role; // "STUDENT" hoặc "LANDLORD"
        private Map<String, Object> studentProfile;
        private Map<String, Object> landlordProfile;
        public long getId() { return id; }
        public String getEmail() { return email; }
        public String getFullName() { return full_name; }
        public String getPhoneNumber() { return phone_number; }
        public String getAvatarUrl() { return avatar_url; }
        public String getRole() { return role; }
        public Map<String, Object> getStudentProfile() { return studentProfile; }
        public Map<String, Object> getLandlordProfile() { return landlordProfile; }
    }
    public static class TokenData {
        private String access_token;
        private String refresh_token;
        public String getAccessToken() { return access_token; }
        public String getRefreshToken() { return refresh_token; }
    }
}
