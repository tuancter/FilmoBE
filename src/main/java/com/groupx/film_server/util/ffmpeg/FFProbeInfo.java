package com.groupx.film_server.util.ffmpeg;

/**
 * DTO chứa thông tin từ ffprobe
 */
public class FFProbeInfo {
    private double durationSeconds;
    private int width;
    private int height;
    private String qualityLabel; // e.g. 1080p

    public FFProbeInfo() {}

    public FFProbeInfo(double durationSeconds, int width, int height, String qualityLabel) {
        this.durationSeconds = durationSeconds;
        this.width = width;
        this.height = height;
        this.qualityLabel = qualityLabel;
    }

    public double getDurationSeconds() {
        return durationSeconds;
    }

    public void setDurationSeconds(double durationSeconds) {
        this.durationSeconds = durationSeconds;
    }

    public int getWidth() {
        return width;
    }

    public void setWidth(int width) {
        this.width = width;
    }

    public int getHeight() {
        return height;
    }

    public void setHeight(int height) {
        this.height = height;
    }

    public String getQualityLabel() {
        return qualityLabel;
    }

    public void setQualityLabel(String qualityLabel) {
        this.qualityLabel = qualityLabel;
    }

    @Override
    public String toString() {
        return "FFProbeInfo{" +
                "durationSeconds=" + durationSeconds +
                ", width=" + width +
                ", height=" + height +
                ", qualityLabel='" + qualityLabel + '\'' +
                '}';
    }
}
