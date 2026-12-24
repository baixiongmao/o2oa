package com.x.program.center.jaxrs.weblogo;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.x.base.core.project.http.ActionResult;
import com.x.base.core.project.http.EffectivePerson;
import com.x.base.core.project.jaxrs.WrapBoolean;
import com.x.base.core.project.logger.Logger;
import com.x.base.core.project.logger.LoggerFactory;

class ActionUpload extends BaseAction {

	private static final Logger LOGGER = LoggerFactory.getLogger(ActionUpload.class);

	ActionResult<Wo> execute(EffectivePerson effectivePerson, String name, byte[] bytes) throws Exception {
		ActionResult<Wo> result = new ActionResult<>();
		checkManager(effectivePerson);
		List<LogoType> types = LogoType.parse(name);
		LogoImages images = new LogoImages(bytes);
		// 全部转换成功后再写文件, 图片有问题时不会只改一半
		Map<LogoType, byte[]> converted = new LinkedHashMap<>();
		for (LogoType type : types) {
			// 统一设置时加载动画也用 logo 生成, 单独设置时可以直接使用上传的 gif
			boolean generate = type == LogoType.LOADING && types.size() > 1;
			converted.put(type, generate ? images.breath() : images.convert(type));
		}
		synchronized (LOCK) {
			LogoStore store = new LogoStore();
			for (Map.Entry<LogoType, byte[]> entry : converted.entrySet()) {
				store.write(entry.getKey(), entry.getValue());
			}
		}
		flushIfNecessary(effectivePerson, types);
		LOGGER.info("{}修改页面logo: {}.", effectivePerson.getDistinguishedName(), name);
		Wo wo = new Wo();
		wo.setValue(true);
		result.setData(wo);
		return result;
	}

	public static class Wo extends WrapBoolean {

		private static final long serialVersionUID = 4075113985360125507L;

	}

}
