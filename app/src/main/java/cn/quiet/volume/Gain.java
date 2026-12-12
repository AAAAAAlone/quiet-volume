package cn.quiet.volume;

final class Gain {
    static int clamp(int percent) { return Math.max(10, Math.min(100, percent)); }
    static float db(int percent) { return (float)(20 * Math.log10(clamp(percent) / 100.0)); }
}
