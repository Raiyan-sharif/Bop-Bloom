# Keep enums used by DataStore Preference valueOf calls
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Keep Compose and Material 3 entry points
-keep class raiyan.student.bopandbloom.** { *; }

# Keep AudioTrack sonification and Native fast mixer references
-keep class android.media.AudioTrack { *; }
-keep class android.media.AudioAttributes { *; }
-keep class android.media.AudioFormat { *; }

# Keep TextToSpeech references
-keep class android.speech.tts.TextToSpeech { *; }
-keep class android.speech.tts.UtteranceProgressListener { *; }
