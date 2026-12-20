package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = Firebase.auth.currentUser
    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

fun userFriendlyFirestoreError(exception: Throwable): String {
    val root = generateSequence(exception) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
    return when (root?.code) {
        FirebaseFirestoreException.Code.PERMISSION_DENIED ->
            "دسترسی به این اطلاعات مجاز نیست. لطفاً دوباره وارد حساب خود شوید."
        FirebaseFirestoreException.Code.UNAVAILABLE ->
            "ارتباط با سرور برقرار نشد. اتصال اینترنت را بررسی کنید."
        FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED ->
            "سهمیه استفاده روزانه پایگاه داده به پایان رسیده است."
        FirebaseFirestoreException.Code.NOT_FOUND ->
            "نذر مورد نظر یافت نشد."
        else -> "خطا در ارتباط با پایگاه داده. لطفاً دوباره تلاش کنید."
    }
}
