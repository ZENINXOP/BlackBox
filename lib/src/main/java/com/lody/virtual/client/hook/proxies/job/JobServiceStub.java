// Telegram - @ZENINXOP
package com.lody.virtual.client.hook.proxies.job;

import android.annotation.TargetApi;
import android.app.job.JobInfo;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import com.lody.virtual.client.hook.base.BinderInvocationProxy;
import com.lody.virtual.client.hook.base.MethodProxy;
import com.lody.virtual.client.ipc.VJobScheduler;
import com.lody.virtual.helper.compat.ParceledListSliceCompat;
import com.lody.virtual.helper.utils.ComponentUtils;

import java.lang.reflect.Method;
import java.util.List;

import mirror.android.app.job.IJobScheduler;
import mirror.android.app.job.JobWorkItem;

/**
 * @author Lody
 *
 * @see android.app.job.JobScheduler
 */
@TargetApi(Build.VERSION_CODES.LOLLIPOP)
public class JobServiceStub extends BinderInvocationProxy {

	public JobServiceStub() {
		super(IJobScheduler.Stub.asInterface, Context.JOB_SCHEDULER_SERVICE);
	}

	@Override
	protected void onBindMethods() {
		super.onBindMethods();
		addMethodProxy(new schedule());
		addMethodProxy(new getAllPendingJobs());
		addMethodProxy(new cancelAll());
		addMethodProxy(new cancel());

		if (Build.VERSION.SDK_INT >= 24) {
			addMethodProxy(new getPendingJob());
		}
		if (Build.VERSION.SDK_INT >= 26) {
			addMethodProxy(new enqueue());
		}
	}

	private class getPendingJob extends MethodProxy {
		private getPendingJob() {
		}
		public Object call(Object who, Method method, Object... args) throws Throwable {
			if (args[0] == null) return null;
			return VJobScheduler.get().getPendingJob(((Number) args[0]).intValue());
		}
		public String getMethodName() {
			return "getPendingJob";
		}
	}

	private class enqueue extends MethodProxy {
		private enqueue() {
		}
		public Object call(Object who, Method method, Object... args) throws Throwable {
			JobInfo jobInfo = null;
			for (Object arg : args) {
				if (arg instanceof JobInfo) {
					jobInfo = (JobInfo) arg;
					break;
				}
			}
			if (jobInfo == null) {
				return method.invoke(who, args);
			}
			int workItemIndex = -1;
			for (int i = 0; i < args.length; i++) {
				if (args[i] != null && args[i].getClass().getName().contains("JobWorkItem")) {
					workItemIndex = i;
					break;
				}
			}
			if (workItemIndex < 0) {
				return method.invoke(who, args);
			}
			return VJobScheduler.get().enqueue(
					jobInfo,
					JobServiceStub.this.redirect(args[workItemIndex], MethodProxy.getAppPkg())
			);
		}
		public String getMethodName() {
			return "enqueue";
		}
	}

	private Object redirect(Object item, String pkg) {
		if (item == null) {
			return null;
		}
		Intent originalIntent = (Intent) JobWorkItem.getIntent.call(item, new Object[0]);
		if (originalIntent == null) {
			return item;
		}
		Intent redirectIntentSender = ComponentUtils.redirectIntentSender(4, pkg, originalIntent, null);
		Object newInstance = JobWorkItem.ctor.newInstance(redirectIntentSender);
		JobWorkItem.mWorkId.set(newInstance, JobWorkItem.mWorkId.get(item));
		JobWorkItem.mGrants.set(newInstance, JobWorkItem.mGrants.get(item));
		JobWorkItem.mDeliveryCount.set(newInstance, JobWorkItem.mDeliveryCount.get(item));
		return newInstance;
	}

	private class schedule extends MethodProxy {

		@Override
		public String getMethodName() {
			return "schedule";
		}

		@Override
		public Object call(Object who, Method method, Object... args) throws Throwable {
			JobInfo jobInfo = null;
			for (Object arg : args) {
				if (arg instanceof JobInfo) {
					jobInfo = (JobInfo) arg;
					break;
				}
			}
			if (jobInfo == null) {
				return method.invoke(who, args);
			}
			return VJobScheduler.get().schedule(jobInfo);
		}
	}

	private class getAllPendingJobs extends MethodProxy {

		@Override
		public String getMethodName() {
			return "getAllPendingJobs";
		}

		@Override
		public Object call(Object who, Method method, Object... args) throws Throwable {
			List<JobInfo> jobs = VJobScheduler.get().getAllPendingJobs();
			if (ParceledListSliceCompat.isReturnParceledListSlice(method)) {
				return ParceledListSliceCompat.create(jobs);
			}
			return jobs;
		}
	}

	private class cancelAll extends MethodProxy {

		@Override
		public String getMethodName() {
			return "cancelAll";
		}

		@Override
		public Object call(Object who, Method method, Object... args) throws Throwable {
			VJobScheduler.get().cancelAll();
			return 0;
		}
	}

	private class cancel extends MethodProxy {

		@Override
		public String getMethodName() {
			return "cancel";
		}

		@Override
		public Object call(Object who, Method method, Object... args) throws Throwable {
			if (args[0] == null) return 0;
			int jobId = ((Number) args[0]).intValue();
			VJobScheduler.get().cancel(jobId);
			return 0;
		}
	}
}
