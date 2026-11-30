package com.example.sbms;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.Field;
import retrofit2.http.FormUrlEncoded;
import retrofit2.http.POST;
import com.example.sbms.model.GoogleLoginRequest;
import com.example.sbms.model.GoogleBusinessRegistrationRequest;

public interface ApiService {

    @POST("register")
    Call<Business> registerBusiness(@Body Business business);

    // Changed to use @FormUrlEncoded to match backend @RequestParam
    @FormUrlEncoded
    @POST("login")
    Call<Business> loginBusiness(@Field("email") String email, @Field("password") String password);

    @POST("google")
    Call<Business> loginWithGoogle(@Body GoogleLoginRequest request);

    @POST("google/register")
    Call<Business> registerWithGoogle(@Body GoogleBusinessRegistrationRequest request);
}
