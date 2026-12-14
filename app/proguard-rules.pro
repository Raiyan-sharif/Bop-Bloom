# Keep enums used by DataStore Preference valueOf serialization
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
