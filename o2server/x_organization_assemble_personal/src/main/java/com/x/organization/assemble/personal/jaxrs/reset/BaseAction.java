package com.x.organization.assemble.personal.jaxrs.reset;

import java.util.List;

import javax.persistence.EntityManager;
import javax.persistence.criteria.CriteriaBuilder;
import javax.persistence.criteria.CriteriaQuery;
import javax.persistence.criteria.Predicate;
import javax.persistence.criteria.Root;

import org.apache.commons.lang3.BooleanUtils;
import org.apache.commons.lang3.StringUtils;

import com.x.base.core.container.EntityManagerContainer;
import com.x.base.core.project.cache.CacheManager;
import com.x.base.core.project.config.Config;
import com.x.base.core.project.jaxrs.StandardJaxrsAction;
import com.x.base.core.project.tools.Crypto;
import com.x.organization.assemble.personal.Business;
import com.x.organization.core.entity.Person;
import com.x.organization.core.entity.Person_;
import com.x.organization.core.entity.enums.PersonStatusEnum;

abstract class BaseAction extends StandardJaxrsAction {
	Boolean credentialExisted(EntityManagerContainer emc, String credential) throws Exception {
		EntityManager em = emc.get(Person.class);
		CriteriaBuilder cb = em.getCriteriaBuilder();
		CriteriaQuery<Long> cq = cb.createQuery(Long.class);
		Root<Person> root = cq.from(Person.class);
		Predicate p = cb.equal(root.get(Person_.name), credential);
		p = cb.or(p, cb.equal(root.get(Person_.mobile), credential));
		p = cb.or(p, cb.equal(root.get(Person_.id), credential));
		cq.select(cb.count(root.get(Person_.id))).where(p);
		if (em.createQuery(cq).getSingleResult() == 1) {
			return true;
		} else {
			return false;
		}
	}

	/** 禁用的用户不能重置密码. */
	protected boolean resettable(Person person) {
		return person != null && !StringUtils.equalsAny(person.getStatus(), PersonStatusEnum.BAN.getValue(),
				PersonStatusEnum.DELETE.getValue());
	}

	/** 重置密码, 已经锁定的用户同时解锁. */
	protected void resetPassword(Business business, Person person, String password) throws Exception {
		EntityManagerContainer emc = business.entityManagerContainer();
		emc.beginTransaction(Person.class);
		business.person().setPassword(person, password);
		person.setFailureCount(0);
		if (PersonStatusEnum.LOCK.getValue().equals(person.getStatus())) {
			person.setStatus(PersonStatusEnum.NORMAL.getValue());
			person.setStatusDes("");
			person.setLockExpireTime(null);
		}
		emc.commit();
		CacheManager.notify(Person.class);
	}

	/** 查找用户, 名称不重复时也可以使用名称, 与登录一致. */
	protected Person findPerson(Business business, String credential) throws Exception {
		if (Config.token().isInitialManager(credential)) {
			return null;
		}
		Person person = business.person().getWithCredential(credential);
		String id = person == null ? null : person.getId();
		if (id == null) {
			EntityManager em = business.entityManagerContainer().get(Person.class);
			CriteriaBuilder cb = em.getCriteriaBuilder();
			CriteriaQuery<String> cq = cb.createQuery(String.class);
			Root<Person> root = cq.from(Person.class);
			cq.select(root.get(Person_.id)).where(cb.equal(root.get(Person_.name), credential));
			List<String> ids = em.createQuery(cq).setMaxResults(2).getResultList();
			id = ids.size() == 1 ? ids.get(0) : null;
		}
		return id == null ? null : business.entityManagerContainer().find(id, Person.class);
	}

	protected String decrypt(String text) throws Exception {
		return BooleanUtils.isTrue(Config.token().getRsaEnable()) ? Crypto.rsaDecrypt(text, Config.privateKey()) : text;
	}

	protected static String mailKey(Person person) {
		return "reset:" + person.getId();
	}

}
