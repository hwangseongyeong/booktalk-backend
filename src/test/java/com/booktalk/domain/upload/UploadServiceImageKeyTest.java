package com.booktalk.domain.upload;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.ObjectProvider;
import software.amazon.awssdk.services.s3.S3Client;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/** 탈퇴 시 이미지 정리: 우리 저장소 URL만 키로 바꾸고, 외부 URL은 건너뛴다. */
class UploadServiceImageKeyTest {

	@TempDir Path dir;

	@SuppressWarnings("unchecked")
	private UploadService service(String publicBaseUrl) {
		return new UploadService(dir.toString(), "local", "", publicBaseUrl, mock(ObjectProvider.class));
	}

	@Test
	@DisplayName("백엔드 프록시 URL과 CDN URL은 저장 키로, 외부·이상한 URL은 null")
	void imageKeyOf() {
		UploadService s = service("https://cdn.text42.app/");
		assertThat(s.imageKeyOf("/api/v1/uploads/images/20261201/abc.jpg")).isEqualTo("20261201/abc.jpg");
		assertThat(s.imageKeyOf("https://cdn.text42.app/images/20261201/abc.png")).isEqualTo("20261201/abc.png");
		assertThat(s.imageKeyOf("https://k.kakaocdn.net/dn/profile.jpg")).isNull();
		assertThat(s.imageKeyOf("/api/v1/uploads/images/../etc/passwd")).isNull();
		assertThat(s.imageKeyOf(null)).isNull();
	}

	@Test
	@DisplayName("트랜잭션 밖에서는 바로 로컬 파일을 지운다(null·외부 URL 섞여도 무시)")
	void deleteImagesAfterCommit_local() throws Exception {
		Path file = dir.resolve("images/20261201/abc.jpg");
		Files.createDirectories(file.getParent());
		Files.writeString(file, "x");

		service(null).deleteImagesAfterCommit(Arrays.asList(
				"/api/v1/uploads/images/20261201/abc.jpg", null, "https://k.kakaocdn.net/a.jpg"));

		assertThat(file).doesNotExist();
	}
}
