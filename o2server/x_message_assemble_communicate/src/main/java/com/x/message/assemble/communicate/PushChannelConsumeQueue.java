package com.x.message.assemble.communicate;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import javax.persistence.EntityManager;
import javax.persistence.criteria.CriteriaBuilder;
import javax.persistence.criteria.CriteriaQuery;
import javax.persistence.criteria.Predicate;
import javax.persistence.criteria.Root;

import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.time.DateUtils;

import com.google.gson.JsonObject;
import com.x.base.core.container.EntityManagerContainer;
import com.x.base.core.container.factory.EntityManagerContainerFactory;
import com.x.base.core.entity.JpaObject_;
import com.x.base.core.project.x_jpush_assemble_control;
import com.x.base.core.project.gson.GsonPropertyObject;
import com.x.base.core.project.logger.Logger;
import com.x.base.core.project.logger.LoggerFactory;
import com.x.base.core.project.queue.AbstractQueue;
import com.x.message.core.entity.Message;
import com.x.message.core.entity.Message_;

/** FCM 和 Telegram 推送队列, 模板和发送由推送服务 x_jpush_assemble_control 完成. */
public class PushChannelConsumeQueue extends AbstractQueue<Message> {

	private static final Logger LOGGER = LoggerFactory.getLogger(PushChannelConsumeQueue.class);

	private static final String STATUS_RETRY = "retry";
	private static final int MAX_FAILURE = 5;
	private static final long OVERSTAY_INTERVAL = 10 * 60 * 1000L;

	private final String channel;
	private long overstayTime = System.currentTimeMillis();

	public PushChannelConsumeQueue(String channel) {
		this.channel = channel;
	}

	@Override
	protected void execute(Message message) throws Exception {
		boolean available = message == null || push(message);
		// 网络恢复后补发之前没有发出去的消息, 网络不通时不重复尝试
		if (available && System.currentTimeMillis() - overstayTime > OVERSTAY_INTERVAL) {
			overstayTime = System.currentTimeMillis();
			for (Message o : listOverstay()) {
				if (!push(o)) {
					break;
				}
			}
		}
	}

	/** 返回 false 表示暂时无法发送. */
	private boolean push(Message message) {
		String status = STATUS_RETRY;
		String reason;
		try {
			JsonObject wi = new JsonObject();
			wi.addProperty("type", message.getType());
			wi.addProperty("person", message.getPerson());
			wi.addProperty("title", message.getTitle());
			wi.addProperty("body", message.getBody());
			Result result = ThisApplication.context().applications()
					.postQuery(x_jpush_assemble_control.class, "pushchannel/send/" + channel, wi).getData(Result.class);
			status = result.getStatus();
			reason = result.getMessage();
		} catch (Exception e) {
			reason = e.getMessage();
			LOGGER.error(e);
		}
		boolean retry = STATUS_RETRY.equals(status);
		update(message.getId(), retry, reason);
		return !retry;
	}

	private void update(String id, boolean retry, String reason) {
		try (EntityManagerContainer emc = EntityManagerContainerFactory.instance().create()) {
			Message message = emc.find(id, Message.class);
			if (null != message) {
				emc.beginTransaction(Message.class);
				if (retry) {
					Integer failure = message.getProperties().getFailure();
					message.getProperties().setFailure(failure == null ? 1 : failure + 1);
				}
				message.getProperties().setError(StringUtils.trimToNull(reason));
				message.setConsumed(!retry);
				emc.commit();
			}
		} catch (Exception e) {
			LOGGER.error(e);
		}
	}

	/** 一天以内, 失败次数不多的消息. */
	private List<Message> listOverstay() {
		List<Message> list = new ArrayList<>();
		try (EntityManagerContainer emc = EntityManagerContainerFactory.instance().create()) {
			EntityManager em = emc.get(Message.class);
			CriteriaBuilder cb = em.getCriteriaBuilder();
			CriteriaQuery<Message> cq = cb.createQuery(Message.class);
			Root<Message> root = cq.from(Message.class);
			Predicate p = cb.equal(root.get(Message_.consumer), channel);
			p = cb.and(p, cb.equal(root.get(Message_.consumed), false));
			p = cb.and(p, cb.greaterThan(root.get(JpaObject_.createTime), DateUtils.addDays(new Date(), -1)));
			p = cb.and(p, cb.lessThan(root.get(JpaObject_.updateTime), DateUtils.addMinutes(new Date(), -5)));
			cq.select(root).where(p).orderBy(cb.asc(root.get(JpaObject_.createTime)));
			for (Message o : em.createQuery(cq).setMaxResults(100).getResultList()) {
				Integer failure = o.getProperties().getFailure();
				if (failure == null || failure < MAX_FAILURE) {
					list.add(o);
				}
			}
		} catch (Exception e) {
			LOGGER.error(e);
		}
		return list;
	}

	public static class Result extends GsonPropertyObject {

		private static final long serialVersionUID = 3127005981461320748L;

		private String status;
		private String message;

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

}
