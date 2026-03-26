package io.testpack.loadtest.model;

public enum HttpMethodHint {
	GET,
	POST,
	PUT,
	PATCH,
	DELETE;

	/**
	 * 블랙박스 HTTP 부하에 포함할 수 있는 메서드. DELETE·PUT은 데이터 변경·삭제 위험으로 패키지에서 지원하지 않는다.
	 */
	public boolean isBlackboxSupported() {
		return this != DELETE && this != PUT;
	}
}
