package com.x.jpush.assemble.control.jaxrs.pushchannel;

import org.apache.commons.lang3.StringUtils;

import com.google.gson.JsonElement;
import com.x.base.core.project.config.PushChannels;
import com.x.base.core.project.http.ActionResult;
import com.x.base.core.project.http.EffectivePerson;
import com.x.base.core.project.jaxrs.WrapBoolean;
import com.x.base.core.project.logger.Logger;
import com.x.base.core.project.logger.LoggerFactory;
import com.x.jpush.assemble.control.channel.ChannelCheck;
import com.x.jpush.assemble.control.channel.TemplateException;

class ActionSaveConfig extends BaseAction {

	private static final Logger LOGGER = LoggerFactory.getLogger(ActionSaveConfig.class);

	ActionResult<Wo> execute(EffectivePerson effectivePerson, JsonElement jsonElement) throws Exception {
		checkManager(effectivePerson);
		PushChannels config = this.convertToWrapIn(jsonElement, PushChannels.class);
		PushChannels current = PushChannels.current();
		// 页面上看不到密钥, 留空表示不修改
		if (StringUtils.isBlank(config.getTelegram().getBotToken())) {
			config.getTelegram().setBotToken(current.getTelegram().getBotToken());
		}
		if (StringUtils.isBlank(config.getFcm().getServiceAccount())) {
			config.getFcm().setServiceAccount(current.getFcm().getServiceAccount());
		}
		if (StringUtils.isBlank(config.getProxy().getPassword())) {
			config.getProxy().setPassword(
					StringUtils.isBlank(config.getProxy().getUsername()) ? "" : current.getProxy().getPassword());
		}
		check(config);
		PushChannels.save(config);
		LOGGER.info("{}修改了 FCM 和 Telegram 推送配置.", effectivePerson.getDistinguishedName());
		ActionResult<Wo> result = new ActionResult<>();
		Wo wo = new Wo();
		wo.setValue(true);
		result.setData(wo);
		return result;
	}

	private void check(PushChannels config) throws Exception {
		if (StringUtils.isNotBlank(config.getWebUrl()) && !config.getWebUrl().matches("https?://[^\\s\"'<>]+")) {
			throw new TemplateException("O2OA 访问地址要以 http:// 或 https:// 开头");
		}
		PushChannels.Proxy proxy = config.getProxy();
		if (!PushChannels.Proxy.TYPE_NONE.equals(proxy.getType())
				&& (StringUtils.isBlank(proxy.getHost()) || proxy.getPort() < 1 || proxy.getPort() > 65535)) {
			throw new TemplateException("请填写代理的主机和端口");
		}
		String token = config.getTelegram().getBotToken();
		if (StringUtils.isNotBlank(token) && !token.matches("\\d+:[A-Za-z0-9_-]{20,}")) {
			throw new TemplateException("机器人 token 格式不对, 应类似 123456789:AAxxxx");
		}
		if (!config.getTelegram().getApiUrl().matches("https?://[^\\s\"'<>]+")) {
			throw new TemplateException("Telegram 接口地址要以 http:// 或 https:// 开头");
		}
		if (config.getTelegram().isEnable() && StringUtils.isBlank(token)) {
			throw new TemplateException("启用 Telegram 推送前请先填写机器人 token");
		}
		if (config.getFcm().isEnable() || StringUtils.isNotBlank(config.getFcm().getServiceAccount())) {
			ChannelCheck.serviceAccount(config.getFcm().getServiceAccount());
		}
	}

	public static class Wo extends WrapBoolean {

		private static final long serialVersionUID = -4801993570032289314L;

	}

}
