#include <stdint.h>
#include <jni.h>
#include <stdlib.h>
#include <zstd.h>
JNIEXPORT jbyteArray JNICALL Java_br_com_zcciconverter_Zstd_compress(JNIEnv *env, jclass c, jbyteArray data, jint level) {
    jsize n = (*env)->GetArrayLength(env, data);
    size_t cap = ZSTD_compressBound(n);
    jbyte *in = malloc(n ? n : 1), *out = malloc(cap);
    jbyteArray res = NULL;
    size_t r = 0;
    int ok = 0;
    if (in && out) {
        (*env)->GetByteArrayRegion(env, data, 0, n, in);
        r = ZSTD_compress(out, cap, in, n, level);
        ok = !ZSTD_isError(r);
    }
    if (ok) {
        res = (*env)->NewByteArray(env, r);
        if (res) (*env)->SetByteArrayRegion(env, res, 0, r, out);
    } else {
        jclass ex = (*env)->FindClass(env, "java/io/IOException");
        (*env)->ThrowNew(env, ex, "Falha na compressao Zstandard");
    }
    free(in); free(out);
    return res;
}

JNIEXPORT jlong JNICALL Java_br_com_zcciconverter_Zstd_create(JNIEnv *env, jclass c) {
    return (jlong)(intptr_t)ZSTD_createDStream();
}
JNIEXPORT void JNICALL Java_br_com_zcciconverter_Zstd_free(JNIEnv *env, jclass c, jlong ctx) {
    ZSTD_freeDStream((ZSTD_DStream *)(intptr_t)ctx);
}
JNIEXPORT jlongArray JNICALL Java_br_com_zcciconverter_Zstd_step(JNIEnv *env, jclass c, jlong ctx, jbyteArray input, jint from, jint to, jbyteArray output) {
    jbyte *in = (*env)->GetByteArrayElements(env, input, NULL);
    jbyte *out = (*env)->GetByteArrayElements(env, output, NULL);
    ZSTD_inBuffer i = { in, (size_t)to, (size_t)from };
    ZSTD_outBuffer o = { out, (size_t)(*env)->GetArrayLength(env, output), 0 };
    size_t r = ZSTD_decompressStream((ZSTD_DStream *)(intptr_t)ctx, &o, &i);
    (*env)->ReleaseByteArrayElements(env, input, in, JNI_ABORT);
    (*env)->ReleaseByteArrayElements(env, output, out, 0);
    if (ZSTD_isError(r)) {
        (*env)->ThrowNew(env, (*env)->FindClass(env, "java/io/IOException"), "Dados Zstandard corrompidos");
        return NULL;
    }
    jlong v[3] = { (jlong)(i.pos - from), (jlong)o.pos, (jlong)r };
    jlongArray a = (*env)->NewLongArray(env, 3);
    if (a) (*env)->SetLongArrayRegion(env, a, 0, 3, v);
    return a;
}
