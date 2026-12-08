package io.github.betadecay0.devdoc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import io.github.betadecay0.devdoc.sample.BoardController;

@SpringJUnitWebConfig(DevDocControllerTest.Config.class)
class DevDocControllerTest {

	@Configuration
	@EnableWebMvc
	static class Config {
		@Bean
		BoardController boardController() {
			return new BoardController();
		}

		@Bean
		DevDocController devDocController() {
			return new DevDocController();
		}
	}

	@BeforeAll
	static void spec() {
		DevDocSpec.add("/board/save.do", "게시글 저장",
				DevDocSpec.cols("title", "content"),
				DevDocSpec.cols("fileId"),
				"없음 (ErrorCode 0 이면 성공)",
				"writerId 는 서버가 로그인 정보로 채움");
	}

	private MockMvc mvc;

	@BeforeEach
	void setUp(WebApplicationContext wac) {
		mvc = MockMvcBuilders.webAppContextSetup(wac).build();
	}

	@Test
	void 로컬에서는_전체_엔드포인트가_보인다() throws Exception {
		String html = mvc.perform(get("/devdoc/api.do"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("/board/list.do")))
				.andExpect(content().string(containsString("/board/write")))
				.andExpect(content().string(containsString("/board/view")))
				.andExpect(content().string(not(containsString("<code>/devdoc/api.do</code>"))))
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

		// 스크린샷용으로 저장
		Path out = Paths.get("target", "devdoc-sample.html");
		Files.createDirectories(out.getParent());
		Files.write(out, html.getBytes(StandardCharsets.UTF_8));
	}

	@Test
	void 외부에서_열면_404() throws Exception {
		mvc.perform(get("/devdoc/api.do").with(r -> {
			r.setRemoteAddr("10.0.0.5");
			return r;
		})).andExpect(status().isNotFound());
	}

	@Test
	void 검색어로_거른다() throws Exception {
		mvc.perform(get("/devdoc/api.do").param("q", "/board/write"))
				.andExpect(content().string(containsString("/board/write")))
				.andExpect(content().string(not(containsString("/board/list.do"))));
	}

	@Test
	void 넥사크로_어노테이션은_이름으로_감지하고_스펙의_필수값을_표시한다() throws Exception {
		mvc.perform(get("/devdoc/api.do").param("q", "save.do"))
				.andExpect(content().string(containsString("DataSet <code>inDs</code>")))
				.andExpect(content().string(containsString("BoardVo (여러 건)")))
				.andExpect(content().string(containsString("<tr class=\"required\"><td><code>title</code>")))
				.andExpect(content().string(containsString("&lt;Dataset id=&quot;inDs&quot;&gt;")));
	}

	@Test
	void RequestParam_필수여부는_어노테이션에서_자동으로_읽는다() throws Exception {
		mvc.perform(get("/devdoc/api.do").param("q", "/board/view"))
				.andExpect(content().string(containsString("<tr class=\"required\"><td><code>boardId</code>")))
				.andExpect(content().string(containsString("<tr class=\"optional\"><td><code>withFiles</code>")));
	}

	@Test
	void 검색어_매칭() {
		assertTrue(EndpointScanner.matches("board", "com.example.BoardController", "/x"));
		assertTrue(EndpointScanner.matches("com/example", "com.example.BoardController", "/x"));
		assertTrue(EndpointScanner.matches("/BOARD/li", "a.B", "/board/list.do"));
		assertFalse(EndpointScanner.matches("/board", "com.board.X", "/user/list"));
		assertTrue(EndpointScanner.matches(null, "a", "/b"));
	}

	@Test
	void 부모_클래스_필드부터_나온다() {
		class Parent {
			@SuppressWarnings("unused") private String a;
		}
		class Child extends Parent {
			@SuppressWarnings("unused") private String b;
		}
		assertEquals("a", EndpointScanner.fieldsOf(Child.class).get(0)[0]);
	}
}
