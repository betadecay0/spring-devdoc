package io.github.betadecay0.devdoc;

import java.io.IOException;
import java.util.List;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import org.springframework.beans.factory.BeanFactoryUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/**
 * Swagger 를 쓸 수 없는 환경(폐쇄망, 레거시 Spring MVC, 넥사크로)을 위한 로컬 전용 API 문서 화면.
 * <p>
 * 주소 : {@code /devdoc/api.do} , 검색 : {@code /devdoc/api.do?q=board}
 * <p>
 * 접속한 곳이 localhost 일 때만 열리고, 그 외에는 404 를 돌려준다.
 *
 * @author 황선영
 */
@Controller
public class DevDocController {

	@Autowired
	private ApplicationContext applicationContext;

	@GetMapping("/devdoc/api.do")
	public void api(@RequestParam(value = "q", required = false) String q,
			HttpServletRequest request, HttpServletResponse response) throws IOException {

		if (!isLocalRequest(request)) {
			response.sendError(HttpServletResponse.SC_NOT_FOUND);
			return;
		}

		List<Endpoint> endpoints = EndpointScanner.scan(
				BeanFactoryUtils.beansOfTypeIncludingAncestors(applicationContext, RequestMappingHandlerMapping.class)
						.values(),
				q);

		response.setContentType("text/html;charset=UTF-8");
		response.getWriter().write(DevDocPage.render(request.getContextPath(), q, endpoints));
	}

	/** 접속한 사람이 내 PC 인지 */
	static boolean isLocalRequest(HttpServletRequest request) {
		String ip = request.getRemoteAddr();
		return "127.0.0.1".equals(ip) || "0:0:0:0:0:0:0:1".equals(ip) || "::1".equals(ip);
	}
}
