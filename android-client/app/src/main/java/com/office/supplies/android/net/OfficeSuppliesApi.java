package com.office.supplies.android.net;

import com.office.supplies.android.model.ApiModels;

import java.util.List;
import java.util.Map;

import okhttp3.MultipartBody;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.Multipart;
import retrofit2.http.PATCH;
import retrofit2.http.POST;
import retrofit2.http.PUT;
import retrofit2.http.Part;
import retrofit2.http.Path;
import retrofit2.http.Query;
import retrofit2.http.QueryMap;

/**
 * Retrofit-описание REST API backend. Имена методов соответствуют предметной области
 * «Заявки на офисные материалы».
 */
public interface OfficeSuppliesApi {

    // ------------------------------------------------------------- auth

    @POST("auth/login")
    Call<ApiModels.TokenPair> login(@Body ApiModels.LoginRequest request);

    @POST("auth/refresh")
    Call<ApiModels.TokenPair> refresh(@Body ApiModels.RefreshRequest request);

    @POST("auth/logout")
    Call<Void> logout(@Body ApiModels.RefreshRequest request);

    @GET("auth/me")
    Call<ApiModels.UserResponse> me();

    @POST("auth/change-password")
    Call<ApiModels.UserResponse> changePassword(@Body ApiModels.ChangePasswordRequest request);

    @POST("auth/accounts")
    Call<ApiModels.UserResponse> createAccount(@Body ApiModels.CreateAccountRequest request);

    // ------------------------------------------------------------ users

    @GET("users")
    Call<List<ApiModels.UserResponse>> users(@Query("query") String query);

    @PUT("users/{id}")
    Call<ApiModels.UserResponse> updateUser(@Path("id") long id,
                                            @Body ApiModels.UserUpdateRequest request);

    @PATCH("users/{id}/enabled")
    Call<ApiModels.UserResponse> setUserEnabled(@Path("id") long id,
                                                @Body ApiModels.EnabledRequest request);

    @POST("users/{id}/reset-password")
    Call<ApiModels.ResetPasswordResponse> resetPassword(@Path("id") long id);

    // ----------------------------------------------------- requests main

    @GET("requests/page")
    Call<ApiModels.PageResponse<ApiModels.RequestListItem>> requestPage(@QueryMap Map<String, String> query);

    @GET("requests/{id}/full")
    Call<ApiModels.RequestDetails> requestDetails(@Path("id") long id);

    @POST("requests")
    Call<ApiModels.RequestResponse> createRequest(@Body ApiModels.RequestCreateRequest request);

    @PUT("requests/{id}")
    Call<ApiModels.RequestResponse> updateRequest(@Path("id") long id,
                                                  @Body ApiModels.RequestHeaderRequest request);

    @PATCH("requests/{id}/status")
    Call<ApiModels.RequestResponse> changeRequestStatus(@Path("id") long id,
                                                        @Body ApiModels.StatusChangeRequest request);

    @POST("requests/{id}/items")
    Call<ApiModels.ItemResponse> addRequestItem(@Path("id") long id,
                                                @Body ApiModels.ItemRequest request);

    @PUT("requests/{id}/items/{itemId}")
    Call<Void> updateRequestItem(@Path("id") long id, @Path("itemId") long itemId,
                                 @Body ApiModels.ItemRequest request);

    @DELETE("requests/{id}/items/{itemId}")
    Call<Void> deleteRequestItem(@Path("id") long id, @Path("itemId") long itemId);

    @POST("requests/{id}/archive")
    Call<ApiModels.RequestDetails> archiveRequest(@Path("id") long id);

    @POST("requests/{id}/restore")
    Call<ApiModels.RequestDetails> restoreRequest(@Path("id") long id);

    @DELETE("requests/{id}/final")
    Call<Void> finalDeleteRequest(@Path("id") long id);

    // ------------------------------------------------------------ tags

    @GET("requests/{id}/tags")
    Call<List<String>> tags(@Path("id") long id);

    @POST("requests/{id}/tags")
    Call<List<String>> addTag(@Path("id") long id, @Body ApiModels.TagRequest request);

    @DELETE("requests/{id}/tags")
    Call<List<String>> removeTag(@Path("id") long id, @Query("tag") String tag);

    // ----------------------------------------------------------- notes

    @GET("requests/{id}/notes")
    Call<List<ApiModels.NoteResponse>> notes(@Path("id") long id);

    @POST("requests/{id}/notes")
    Call<ApiModels.NoteResponse> addNote(@Path("id") long id, @Body ApiModels.NoteRequest request);

    @PUT("requests/{id}/notes/{noteId}")
    Call<ApiModels.NoteResponse> updateNote(@Path("id") long id, @Path("noteId") long noteId,
                                            @Body ApiModels.NoteRequest request);

    @DELETE("requests/{id}/notes/{noteId}")
    Call<Void> deleteNote(@Path("id") long id, @Path("noteId") long noteId);

    // ------------------------------------------------- armor-bulk and CSV

    @POST("requests/bulk/archive")
    Call<ApiModels.BulkResult> bulkArchive(@Body ApiModels.BulkIdsRequest request);

    @POST("requests/bulk/restore")
    Call<ApiModels.BulkResult> bulkRestore(@Body ApiModels.BulkIdsRequest request);

    @PATCH("requests/bulk/status")
    Call<ApiModels.BulkResult> bulkStatus(@Body ApiModels.BulkStatusRequest request);

    @POST("requests/bulk/tags/add")
    Call<ApiModels.BulkResult> bulkAddTag(@Body ApiModels.BulkTagRequest request);

    @POST("requests/bulk/tags/remove")
    Call<ApiModels.BulkResult> bulkRemoveTag(@Body ApiModels.BulkTagRequest request);

    @GET("requests/export.csv")
    Call<ResponseBody> exportCsv(@QueryMap Map<String, String> query);

    @Multipart
    @POST("requests/import/validate")
    Call<ApiModels.ImportValidation> validateCsv(@Part MultipartBody.Part file);

    @Multipart
    @POST("requests/import")
    Call<ApiModels.ImportResult> importCsv(@Part MultipartBody.Part file);

    // ----------------------------------------------------- employees

    @GET("employees")
    Call<List<ApiModels.EmployeeResponse>> employees(@QueryMap Map<String, String> query);

    @GET("employees/{id}")
    Call<ApiModels.EmployeeResponse> employee(@Path("id") long id);

    @POST("employees")
    Call<ApiModels.EmployeeResponse> createEmployee(@Body ApiModels.EmployeeRequest request);

    @PUT("employees/{id}")
    Call<ApiModels.EmployeeResponse> updateEmployee(@Path("id") long id,
                                                    @Body ApiModels.EmployeeRequest request);

    @PATCH("employees/{id}/active")
    Call<ApiModels.EmployeeResponse> setEmployeeActive(@Path("id") long id,
                                                       @Body ApiModels.ActiveChangeRequest request);

    // ---------------------------------------------------- statistics

    @GET("statistics/overview")
    Call<ApiModels.StatsOverview> statsOverview();

    @GET("statistics/total-buckets")
    Call<List<ApiModels.TotalBucket>> totalBuckets();

    @GET("statistics/statuses")
    Call<List<ApiModels.StatusStatResponse>> statusStats();

    @GET("statistics/employees")
    Call<List<ApiModels.EmployeeStatResponse>> topEmployees(@Query("limit") int limit);

    // --------------------------------------------------------- audit

    @GET("audit")
    Call<ApiModels.PageResponse<ApiModels.AuditEventResponse>> audit(@QueryMap Map<String, String> query);
}
