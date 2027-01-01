#include <jni.h>
#include <whisper.h>
#include <string>
#include <vector>
#include <mutex>
#include <algorithm>
#include <cstring>
#include <list>

namespace {
std::mutex model_lock;
struct Entry {std::string path; whisper_context *context;};
std::list<Entry> cache;
void trim_cache(size_t limit) {
    while(cache.size()>limit){whisper_free(cache.back().context);cache.pop_back();}
}
whisper_context *model_for(const std::string &path, int cache_limit) {
    const size_t limit=(size_t)std::clamp(cache_limit,1,2);
    for(auto it=cache.begin();it!=cache.end();++it)if(it->path==path){
        auto *ctx=it->context;cache.splice(cache.begin(),cache,it);trim_cache(limit);return ctx;
    }
    trim_cache(limit-1);
    auto params=whisper_context_default_params();params.use_gpu=false;
    auto *ctx=whisper_init_from_file_with_params(path.c_str(),params);
    if(ctx)cache.push_front({path,ctx});
    return ctx;
}
void fail(JNIEnv *env, const char *message) {
    jclass type = env->FindClass("java/io/IOException");
    if (type) env->ThrowNew(type, message);
}
std::string string_arg(JNIEnv *env, jstring value) {
    const char *p = env->GetStringUTFChars(value, nullptr);
    if (!p) return {};
    std::string result(p);
    env->ReleaseStringUTFChars(value, p);
    return result;
}
}
extern "C" JNIEXPORT jbyteArray JNICALL
Java_vn_lbt_assistant_AiSpeech_nativeDecode(JNIEnv *env, jclass, jstring filename,
                                            jstring lang, jshortArray waveform, jint threads, jint cache_limit) {
    if (!filename || !lang || !waveform) { fail(env, "Missing model or audio"); return nullptr; }
    const std::string path = string_arg(env, filename);
    const std::string language = string_arg(env, lang);
    const jsize count = env->GetArrayLength(waveform);
    if (count < 3200 || count > 480000 || whisper_lang_id(language.c_str()) < 0) {
        fail(env, "Invalid audio or language"); return nullptr;
    }
    std::vector<jshort> pcm(count);
    env->GetShortArrayRegion(waveform, 0, count, pcm.data());
    if (env->ExceptionCheck()) return nullptr;
    std::vector<float> samples(count);
    for (jsize i=0; i<count; ++i) samples[i] = pcm[i] / 32768.0f;
    std::lock_guard<std::mutex> lock(model_lock);
    auto *cached=model_for(path,cache_limit);
    if(!cached){fail(env,"Cannot load AI speech model");return nullptr;}
    auto params = whisper_full_default_params(WHISPER_SAMPLING_GREEDY);
    params.language = language.c_str();
    params.translate = false;
    params.no_context = true;
    params.no_timestamps = true;
    params.print_special = false;
    params.print_realtime = false;
    params.print_progress = false;
    params.print_timestamps = false;
    params.suppress_blank = true;
    params.n_threads = std::clamp((int)threads, 1, 6);
    params.temperature = 0.0f;
    params.temperature_inc = 0.0f;
    params.greedy.best_of = 1;
    if (whisper_full(cached, params, samples.data(), count) != 0) {
        fail(env, "AI speech recognition failed"); return nullptr;
    }
    std::string text;
    for (int i=0; i<whisper_full_n_segments(cached); ++i) {
        const char *s = whisper_full_get_segment_text(cached, i);
        if (s) text += s;
    }
    auto result = env->NewByteArray((jsize)text.size());
    if (result && !text.empty())
        env->SetByteArrayRegion(result, 0, (jsize)text.size(), reinterpret_cast<const jbyte*>(text.data()));
    return result;
}
extern "C" JNIEXPORT void JNICALL
Java_vn_lbt_assistant_AiSpeech_nativeRelease(JNIEnv *, jclass) {
    std::lock_guard<std::mutex> lock(model_lock);
    trim_cache(0);
}


extern "C" JNIEXPORT void JNICALL
Java_vn_lbt_assistant_AiSpeech_nativePrepare(JNIEnv *env,jclass,jstring filename,jint limit) {
    if(!filename){fail(env,"Missing model");return;}
    auto path=string_arg(env,filename);
    std::lock_guard<std::mutex> lock(model_lock);
    if(!model_for(path,limit))fail(env,"Cannot load AI speech model");
}
