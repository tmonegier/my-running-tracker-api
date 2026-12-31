package com.tmonegier.runningtracker;

import org.postgresql.ssl.DefaultJavaSSLFactory;
import org.springframework.aot.hint.MemberCategory;
import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.RuntimeHintsRegistrar;

/** What GraalVM cannot see by itself: this class is only named in the database address. */
class NativeHints implements RuntimeHintsRegistrar {

	@Override
	public void registerHints(RuntimeHints hints, ClassLoader classLoader) {
		hints.reflection().registerType(DefaultJavaSSLFactory.class, MemberCategory.INVOKE_PUBLIC_CONSTRUCTORS);
	}

}
