package com.x.jpush.assemble.control.channel;

import com.x.base.core.project.annotation.FieldDescribe;
import com.x.base.core.project.gson.GsonPropertyObject;

/** 推送结果. */
public class SendResult extends GsonPropertyObject {

	private static final long serialVersionUID = 1349827730915531406L;

	/** 至少发到了一个设备 */
	public static final String SUCCESS = "success";
	/** 不需要发送: 没有绑定, 不满足条件 */
	public static final String SKIP = "skip";
	/** 网络等临时问题, 可以重试 */
	public static final String RETRY = "retry";
	/** 模板或配置有误, 重试没有意义 */
	public static final String ERROR = "error";

	@FieldDescribe("结果: success, skip, retry, error")
	private String status;
	@FieldDescribe("说明")
	private String message;

	public SendResult() {
		// gson
	}

	public SendResult(String status, String message) {
		this.status = status;
		this.message = message;
	}

	public String getStatus() {
		return status;
	}

	public void setStatus(String status) {
		this.status = status;
	}

	public String getMessage() {
		return message;
	}

	public void setMessage(String message) {
		this.message = message;
	}

}
