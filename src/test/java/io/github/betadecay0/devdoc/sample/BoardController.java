package io.github.betadecay0.devdoc.sample;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 테스트와 스크린샷용 예시 컨트롤러 (게시판) */
@RestController
@RequestMapping("/board")
public class BoardController {

	public static class BoardVo {
		private String boardId;
		private String title;
		private String content;
		private String fileId;
		private String writerId;	// 서버가 세션으로 채움

		public String getTitle() {
			return title;
		}

		public void setTitle(String title) {
			this.title = title;
		}
	}

	/** 넥사크로 방식 (XML 데이터셋) */
	@RequestMapping("/list.do")
	public List<BoardVo> list(@ParamDataSet(name = "dsSearch", required = false) BoardVo search) {
		return Collections.emptyList();
	}

	/** 넥사크로 방식 - 여러 건 */
	@RequestMapping("/save.do")
	public String save(@ParamDataSet(name = "inDs") List<BoardVo> rows) {
		return "ok";
	}

	/** 일반 REST 방식 (JSON) */
	@PostMapping("/write")
	public Map<String, String> write(@RequestBody BoardVo vo) {
		return Collections.singletonMap("boardId", "B001");
	}

	/** 쿼리 파라미터 */
	@GetMapping("/view")
	public Map<String, String> view(@RequestParam("boardId") String boardId,
			@RequestParam(value = "withFiles", required = false) Boolean withFiles) {
		return Collections.singletonMap("boardId", boardId);
	}
}
