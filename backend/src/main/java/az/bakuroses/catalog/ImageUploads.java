package az.bakuroses.catalog;

import az.bakuroses.common.web.WebConfig;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

@Component
public class ImageUploads {
  public ImageUploads() throws IOException {
    Files.createDirectories(WebConfig.UPLOAD_ROOT.resolve("products"));
    Files.createDirectories(WebConfig.UPLOAD_ROOT.resolve("categories"));
  }

  public String save(MultipartFile file, String folder) throws IOException {
    String type = file.getContentType();
    if (type == null || !type.startsWith("image/")) {
      throw new IllegalArgumentException("Only image files are allowed");
    }

    String name = UUID.randomUUID() + extension(file.getOriginalFilename());
    Path dir = WebConfig.UPLOAD_ROOT.resolve(folder);
    Files.createDirectories(dir);
    try (InputStream in = file.getInputStream()) {
      Files.copy(in, dir.resolve(name), StandardCopyOption.REPLACE_EXISTING);
    }
    return "/uploads/" + folder + "/" + name;
  }

  static String extension(String originalName) {
    if (originalName == null) return "";
    String base = originalName.substring(Math.max(originalName.lastIndexOf('/'), originalName.lastIndexOf('\\')) + 1);
    int dot = base.lastIndexOf('.');
    if (dot <= 0) return "";
    return base.substring(dot).toLowerCase();
  }
}
