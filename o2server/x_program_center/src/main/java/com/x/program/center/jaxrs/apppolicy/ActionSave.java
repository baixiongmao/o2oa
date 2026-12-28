package com.x.program.center.jaxrs.apppolicy;

import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;

import org.apache.commons.lang3.StringUtils;

import com.google.gson.JsonElement;
import com.x.base.core.project.config.AppPolicy;
import com.x.base.core.project.http.ActionResult;
import com.x.base.core.project.http.EffectivePerson;
import com.x.base.core.project.jaxrs.WrapBoolean;
import com.x.base.core.project.logger.Logger;
import com.x.base.core.project.logger.LoggerFactory;
import com.x.base.core.project.tools.DateTools;

/** 保存全部内容, 没有内容的语言不保存. */
class ActionSave extends BaseAction {

	private static final Logger LOGGER = LoggerFactory.getLogger(ActionSave.class);
	private static final int MAX_TITLE = 100;
	private static final int MAX_CONTENT = 100000;

	ActionResult<Wo> execute(EffectivePerson effectivePerson, JsonElement jsonElement) throws Exception {
		checkManager(effectivePerson);
		Wi wi = this.convertToWrapIn(jsonElement, Wi.class);
		AppPolicy old = AppPolicy.current();
		String now = DateTools.format(new Date());
		LinkedHashMap<String, LinkedHashMap<String, AppPolicy.Document>> documents = new LinkedHashMap<>();
		for (String type : AppPolicy.TYPES) {
			LinkedHashMap<String, AppPolicy.Document> map = new LinkedHashMap<>();
			for (Map.Entry<String, AppPolicy.Document> entry : wi.documents(type).entrySet()) {
				AppPolicy.Document document = document(entry.getKey(), entry.getValue());
				if (document != null) {
					AppPolicy.Document last = old.documents(type).get(entry.getKey());
					boolean same = last != null && StringUtils.equals(last.getTitle(), document.getTitle())
							&& StringUtils.equals(last.getContent(), document.getContent());
					document.setUpdateTime(same ? last.getUpdateTime() : now);
					map.put(entry.getKey(), document);
				}
			}
			documents.put(type, map);
		}
		AppPolicy config = new AppPolicy();
		config.setDocuments(documents);
		AppPolicy.save(config);
		LOGGER.info("{} 修改了隐私政策和权限说明.", effectivePerson.getDistinguishedName());
		ActionResult<Wo> result = new ActionResult<>();
		Wo wo = new Wo();
		wo.setValue(true);
		result.setData(wo);
		return result;
	}

	private AppPolicy.Document document(String language, AppPolicy.Document source) throws ExceptionAppPolicy {
		if (source == null || StringUtils.isBlank(source.getContent())) {
			return null;
		}
		if (!language.matches("[A-Za-z]{2,3}(-[A-Za-z0-9]{2,8}){0,3}")) {
			throw new ExceptionAppPolicy("语言不正确: " + language);
		}
		AppPolicy.Document document = new AppPolicy.Document();
		document.setTitle(StringUtils.normalizeSpace(StringUtils.defaultString(source.getTitle())));
		document.setContent(source.getContent().stripTrailing());
		if (document.getTitle().length() > MAX_TITLE) {
			throw new ExceptionAppPolicy("标题不能超过 " + MAX_TITLE + " 个字.");
		}
		if (document.getContent().length() > MAX_CONTENT) {
			throw new ExceptionAppPolicy("内容不能超过 " + MAX_CONTENT + " 个字.");
		}
		return document;
	}

	public static class Wi extends AppPolicy {

		private static final long serialVersionUID = 4019283756610928374L;

	}

	public static class Wo extends WrapBoolean {

		private static final long serialVersionUID = 7364510928837465019L;

	}

}
