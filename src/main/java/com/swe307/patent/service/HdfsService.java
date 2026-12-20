package com.swe307.patent.service;

import jakarta.annotation.PostConstruct;
import org.apache.hadoop.conf.Configuration;
import org.apache.hadoop.fs.FSDataInputStream;
import org.apache.hadoop.fs.FSDataOutputStream;
import org.apache.hadoop.fs.FileSystem;
import org.apache.hadoop.fs.Path;
import org.apache.hadoop.io.IOUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;

@Service
public class HdfsService {

    @Value("${hdfs.uri:hdfs://localhost:9000}")
    private String hdfsUri;

    @Value("${hdfs.base-path:/patent_app/images}")
    private String hdfsBasePath;

    private FileSystem getFileSystem() throws IOException {
        Configuration conf = new Configuration();
        conf.set("fs.defaultFS", hdfsUri);
        conf.set("dfs.client.use.datanode.hostname", "true");
        // Yetki hatalarını önlemek için HDFS izin kontrolünü esnet
        System.setProperty("HADOOP_USER_NAME", System.getProperty("user.name", "ubuntu"));
        return FileSystem.get(URI.create(hdfsUri), conf);
    }

    @PostConstruct
    public void initDefaultImagesInHdfs() {
        try (FileSystem fs = getFileSystem()) {
            Path baseDir = new Path(hdfsBasePath);
            if (!fs.exists(baseDir)) {
                fs.mkdirs(baseDir);
            }
            createSampleImageIfMissing(fs, "patent_101.png", "PATENT #101", "AI Traffic Sensor", new Color(37, 99, 235));
            createSampleImageIfMissing(fs, "patent_102.png", "PATENT #102", "Quantum Key Box", new Color(124, 58, 237));
            createSampleImageIfMissing(fs, "patent_103.png", "PATENT #103", "Bio-Polymer Film", new Color(5, 150, 105));
        } catch (Exception e) {
            System.err.println("[HDFS UYARISI] HDFS baslangic gorselleri olusturulamadi (HDFS calismiyor olabilir): " + e.getMessage());
        }
    }

    private void createSampleImageIfMissing(FileSystem fs, String fileName, String title, String subtitle, Color bgColor) throws IOException {
        Path filePath = new Path(hdfsBasePath + "/" + fileName);
        if (!fs.exists(filePath)) {
            byte[] pngBytes = generateBadgePng(title, subtitle, bgColor);
            try (FSDataOutputStream out = fs.create(filePath, true)) {
                out.write(pngBytes);
            }
        }
    }

    /**
     * Kullanıcının yüklediği dosyayı doğrudan Hadoop HDFS'e kaydeder.
     */
    public String uploadFileToHdfs(MultipartFile file) throws IOException {
        String cleanName = System.currentTimeMillis() + "_" +
                (file.getOriginalFilename() != null ? file.getOriginalFilename().replaceAll("[^a-zA-Z0-9._-]", "_") : "upload.png");

        try (FileSystem fs = getFileSystem()) {
            Path dirPath = new Path(hdfsBasePath);
            if (!fs.exists(dirPath)) {
                fs.mkdirs(dirPath);
            }
            Path destPath = new Path(hdfsBasePath + "/" + cleanName);
            try (InputStream in = file.getInputStream();
                 FSDataOutputStream out = fs.create(destPath, true)) {
                IOUtils.copyBytes(in, out, 4096, true);
            }
        }
        return cleanName;
    }

    /**
     * Dosyayı Hadoop HDFS'ten byte dizisi olarak okur ve tarayıcıya döner.
     */
    public byte[] readFileFromHdfs(String fileName) throws IOException {
        try (FileSystem fs = getFileSystem()) {
            Path filePath = new Path(hdfsBasePath + "/" + fileName);
            if (!fs.exists(filePath)) {
                return generateBadgePng("HDFS 404", fileName, Color.GRAY);
            }
            try (FSDataInputStream in = fs.open(filePath);
                 ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                IOUtils.copyBytes(in, out, 4096, false);
                return out.toByteArray();
            }
        } catch (Exception e) {
            // HDFS kapalıysa bile ekranda durumu gösteren dinamik görsel üret
            return generateBadgePng("HDFS OFFLINE", fileName, new Color(220, 38, 38));
        }
    }

    public boolean isHdfsOnline() {
        try (FileSystem fs = getFileSystem()) {
            return fs.exists(new Path("/"));
        } catch (Exception e) {
            return false;
        }
    }

    public String getHdfsFullUri(String fileName) {
        return hdfsUri + hdfsBasePath + "/" + fileName;
    }

    private byte[] generateBadgePng(String line1, String line2, Color bg) throws IOException {
        BufferedImage img = new BufferedImage(240, 140, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(bg);
        g.fillRect(0, 0, 240, 140);
        g.setColor(Color.WHITE);
        g.setFont(new Font("SansSerif", Font.BOLD, 18));
        g.drawString(line1, 20, 50);
        g.setFont(new Font("SansSerif", Font.PLAIN, 14));
        g.drawString(line2, 20, 80);
        g.setFont(new Font("Monospaced", Font.ITALIC, 11));
        g.drawString("Stored in Hadoop HDFS", 20, 115);
        g.dispose();

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(img, "png", baos);
        return baos.toByteArray();
    }
}
