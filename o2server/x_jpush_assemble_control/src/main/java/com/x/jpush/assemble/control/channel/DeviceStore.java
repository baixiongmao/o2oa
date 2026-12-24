package com.x.jpush.assemble.control.channel;

import java.util.List;

import javax.persistence.EntityManager;
import javax.persistence.criteria.CriteriaBuilder;
import javax.persistence.criteria.CriteriaQuery;
import javax.persistence.criteria.Predicate;
import javax.persistence.criteria.Root;

import org.apache.commons.lang3.StringUtils;

import com.x.base.core.container.EntityManagerContainer;
import com.x.base.core.container.factory.EntityManagerContainerFactory;
import com.x.base.core.entity.annotation.CheckPersistType;
import com.x.base.core.entity.annotation.CheckRemoveType;
import com.x.base.core.project.tools.MD5Tool;
import com.x.jpush.core.entity.PushDevice;
import com.x.jpush.core.entity.PushDevice_;

/** FCM token 和 Telegram 会话的绑定关系, 保存在推送设备表中, 用 pushType 区分. */
public class DeviceStore {

	/** 设备号字段的长度 */
	public static final int MAX_DEVICE_ID = 255;

	private DeviceStore() {
		// nothing
	}

	public static List<PushDevice> listByPerson(String pushType, String person) throws Exception {
		try (EntityManagerContainer emc = EntityManagerContainerFactory.instance().create()) {
			return list(emc, pushType, person, null);
		}
	}

	/**
	 * 绑定. 同一个设备只属于最后一次绑定的人, 避免换人登录后收到别人的消息.
	 *
	 * @param single 每人只保留一个
	 */
	public static void bind(String pushType, String person, String deviceId, String deviceType, boolean single)
			throws Exception {
		try (EntityManagerContainer emc = EntityManagerContainerFactory.instance().create()) {
			emc.beginTransaction(PushDevice.class);
			boolean exists = false;
			for (PushDevice o : list(emc, pushType, null, deviceId)) {
				if (!exists && StringUtils.equals(o.getPerson(), person)) {
					exists = true;
				} else {
					emc.remove(o, CheckRemoveType.all);
				}
			}
			if (single) {
				for (PushDevice o : list(emc, pushType, person, null)) {
					if (!StringUtils.equals(o.getDeviceId(), deviceId)) {
						emc.remove(o, CheckRemoveType.all);
					}
				}
			}
			if (!exists) {
				PushDevice o = new PushDevice();
				o.setDeviceId(deviceId);
				o.setDeviceType(deviceType);
				o.setPushType(pushType);
				o.setPerson(person);
				o.setUnique(MD5Tool.getMD5Str(deviceType + deviceId + pushType + person));
				emc.persist(o, CheckPersistType.all);
			}
			emc.commit();
		}
	}

	/** 按条件解除绑定, person 和 deviceId 至少有一个, 返回数量. */
	public static int unbind(String pushType, String person, String deviceId) throws Exception {
		if (StringUtils.isBlank(person) && StringUtils.isBlank(deviceId)) {
			return 0;
		}
		try (EntityManagerContainer emc = EntityManagerContainerFactory.instance().create()) {
			List<PushDevice> list = list(emc, pushType, person, deviceId);
			if (!list.isEmpty()) {
				emc.beginTransaction(PushDevice.class);
				for (PushDevice o : list) {
					emc.remove(o, CheckRemoveType.all);
				}
				emc.commit();
			}
			return list.size();
		}
	}

	public static long count(String pushType) throws Exception {
		try (EntityManagerContainer emc = EntityManagerContainerFactory.instance().create()) {
			EntityManager em = emc.get(PushDevice.class);
			CriteriaBuilder cb = em.getCriteriaBuilder();
			CriteriaQuery<Long> cq = cb.createQuery(Long.class);
			Root<PushDevice> root = cq.from(PushDevice.class);
			cq.select(cb.count(root)).where(cb.equal(root.get(PushDevice_.pushType), pushType));
			return em.createQuery(cq).getSingleResult();
		}
	}

	private static List<PushDevice> list(EntityManagerContainer emc, String pushType, String person, String deviceId)
			throws Exception {
		EntityManager em = emc.get(PushDevice.class);
		CriteriaBuilder cb = em.getCriteriaBuilder();
		CriteriaQuery<PushDevice> cq = cb.createQuery(PushDevice.class);
		Root<PushDevice> root = cq.from(PushDevice.class);
		Predicate p = cb.equal(root.get(PushDevice_.pushType), pushType);
		if (StringUtils.isNotBlank(person)) {
			p = cb.and(p, cb.equal(root.get(PushDevice_.person), person));
		}
		if (StringUtils.isNotBlank(deviceId)) {
			p = cb.and(p, cb.equal(root.get(PushDevice_.deviceId), deviceId));
		}
		return em.createQuery(cq.select(root).where(p)).getResultList();
	}

}
