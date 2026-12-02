/*
 * Copyright 2002-2022 the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.springframework.beans;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.io.Reader;
import java.io.StringReader;
import java.net.URL;
import java.net.URLConnection;
import java.net.URLStreamHandler;
import java.security.ProtectionDomain;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.Test;

import org.springframework.core.OverridingClassLoader;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.core.io.UrlResource;
import org.springframework.tests.sample.beans.TestBean;

import static org.junit.Assert.*;

/**
 * Specific {@link BeanWrapperImpl} tests.
 *
 * @author Rod Johnson
 * @author Juergen Hoeller
 * @author Alef Arendsen
 * @author Arjen Poutsma
 * @author Chris Beams
 * @author Dave Syer
 */
public final class BeanWrapperTests extends AbstractPropertyAccessorTests {

	@Override
	protected BeanWrapperImpl createAccessor(Object target) {
		return new BeanWrapperImpl(target);
	}

	@Test
	public void setterDoestNotCallGetter() {
		GetterBean target = new GetterBean();
		BeanWrapper accessor = createAccessor(target);
		accessor.setPropertyValue("name", "tom");
		assertTrue("Set name to tom", target.getName().equals("tom"));
	}

	@Test
	public void getterSilentlyFailWithOldValueExtraction() {
		GetterBean target = new GetterBean();
		BeanWrapper accessor = createAccessor(target);
		accessor.setExtractOldValueForEditor(true); // This will call the getter
		accessor.setPropertyValue("name", "tom");
		assertTrue("Set name to tom", target.getName().equals("tom"));
	}

	@Test
	public void setValidAndInvalidPropertyValuesShouldContainExceptionDetails() {
		TestBean target = new TestBean();
		String newName = "tony";
		String invalidTouchy = ".valid";
		try {
			BeanWrapper accessor = createAccessor(target);
			MutablePropertyValues pvs = new MutablePropertyValues();
			pvs.addPropertyValue(new PropertyValue("age", "foobar"));
			pvs.addPropertyValue(new PropertyValue("name", newName));
			pvs.addPropertyValue(new PropertyValue("touchy", invalidTouchy));
			accessor.setPropertyValues(pvs);
			fail("Should throw exception when everything is valid");
		}
		catch (PropertyBatchUpdateException ex) {
			assertTrue("Must contain 2 exceptions", ex.getExceptionCount() == 2);
			// Test validly set property matches
			assertTrue("Vaid set property must stick", target.getName().equals(newName));
			assertTrue("Invalid set property must retain old value", target.getAge() == 0);
			assertTrue("New value of dodgy setter must be available through exception",
					ex.getPropertyAccessException("touchy").getPropertyChangeEvent().getNewValue().equals(invalidTouchy));
		}
	}

	@Test
	public void checkNotWritablePropertyHoldPossibleMatches() {
		TestBean target = new TestBean();
		try {
			BeanWrapper accessor = createAccessor(target);
			accessor.setPropertyValue("ag", "foobar");
			fail("Should throw exception on invalid property");
		}
		catch (NotWritablePropertyException ex) {
			// expected
			assertEquals(1, ex.getPossibleMatches().length);
			assertEquals("age", ex.getPossibleMatches()[0]);
		}
	}

	@Test // Can't be shared; there is no such thing as a read-only field
	public void setReadOnlyMapProperty() {
		TypedReadOnlyMap map = new TypedReadOnlyMap(Collections.singletonMap("key", new TestBean()));
		TypedReadOnlyMapClient target = new TypedReadOnlyMapClient();
		BeanWrapper accessor = createAccessor(target);
		accessor.setPropertyValue("map", map);
	}

	@Test
	public void notWritablePropertyExceptionContainsAlternativeMatch() {
		IntelliBean target = new IntelliBean();
		BeanWrapper bw = createAccessor(target);
		try {
			bw.setPropertyValue("names", "Alef");
		}
		catch (NotWritablePropertyException ex) {
			assertNotNull("Possible matches not determined", ex.getPossibleMatches());
			assertEquals("Invalid amount of alternatives", 1, ex.getPossibleMatches().length);
		}
	}

	@Test
	public void notWritablePropertyExceptionContainsAlternativeMatches() {
		IntelliBean target = new IntelliBean();
		BeanWrapper bw = createAccessor(target);
		try {
			bw.setPropertyValue("mystring", "Arjen");
		}
		catch (NotWritablePropertyException ex) {
			assertNotNull("Possible matches not determined", ex.getPossibleMatches());
			assertEquals("Invalid amount of alternatives", 3, ex.getPossibleMatches().length);
		}
	}

	@Test  // Can't be shared: no type mismatch with a field")
	public void setPropertyTypeMismatch() {
		PropertyTypeMismatch target = new PropertyTypeMismatch();
		BeanWrapper accessor = createAccessor(target);
		accessor.setPropertyValue("object", "a String");
		assertEquals("a String", target.value);
		assertTrue(target.getObject() == 8);
		assertEquals(8, accessor.getPropertyValue("object"));
	}

	@Test
	public void propertyDescriptors() throws Exception {
		TestBean target = new TestBean();
		target.setSpouse(new TestBean());
		BeanWrapper accessor = createAccessor(target);
		accessor.setPropertyValue("name", "a");
		accessor.setPropertyValue("spouse.name", "b");

		assertEquals("a", target.getName());
		assertEquals("b", target.getSpouse().getName());
		assertEquals("a", accessor.getPropertyValue("name"));
		assertEquals("b", accessor.getPropertyValue("spouse.name"));
		assertEquals(String.class, accessor.getPropertyDescriptor("name").getPropertyType());
		assertEquals(String.class, accessor.getPropertyType("spouse.name"));

		assertFalse(accessor.isReadableProperty("class.package"));
		assertFalse(accessor.isReadableProperty("class.module"));
		assertFalse(accessor.isReadableProperty("class.classLoader"));
		assertTrue(accessor.isReadableProperty("class.name"));
		assertTrue(accessor.isReadableProperty("class.simpleName"));
		assertEquals(TestBean.class.getName(), accessor.getPropertyValue("class.name"));
		assertEquals(TestBean.class.getSimpleName(), accessor.getPropertyValue("class.simpleName"));
		assertEquals(String.class, accessor.getPropertyType("class.name"));
		assertEquals(String.class, accessor.getPropertyType("class.simpleName"));

		accessor = createAccessor(new DefaultResourceLoader());

		assertFalse(accessor.isReadableProperty("class.package"));
		assertFalse(accessor.isReadableProperty("class.module"));
		assertFalse(accessor.isReadableProperty("class.classLoader"));
		assertTrue(accessor.isReadableProperty("classLoader"));
		assertTrue(accessor.isWritableProperty("classLoader"));
		OverridingClassLoader ocl = new OverridingClassLoader(getClass().getClassLoader());
		accessor.setPropertyValue("classLoader", ocl);
		assertSame(ocl, accessor.getPropertyValue("classLoader"));

		accessor = createAccessor(new UrlResource("https://spring.io"));

		assertFalse(accessor.isReadableProperty("class.package"));
		assertFalse(accessor.isReadableProperty("class.module"));
		assertFalse(accessor.isReadableProperty("class.classLoader"));
		assertTrue(accessor.isReadableProperty("class.name"));
		assertTrue(accessor.isReadableProperty("class.simpleName"));
		assertTrue(accessor.isReadableProperty("URL.protocol"));
		assertTrue(accessor.isReadableProperty("URL.host"));
		assertTrue(accessor.isReadableProperty("URL.port"));
		assertTrue(accessor.isReadableProperty("URL.file"));
		assertFalse(accessor.isReadableProperty("URL.content"));
		assertFalse(accessor.isReadableProperty("inputStream"));
		assertTrue(accessor.isReadableProperty("filename"));
		assertTrue(accessor.isReadableProperty("description"));

		accessor = createAccessor(new ActiveResource());

		assertTrue(accessor.isReadableProperty("resource"));
	}

	@Test
	public void urlContentNotResolvedThroughPropertyPaths() throws Exception {
		final AtomicInteger connections = new AtomicInteger();
		URL url = new URL(null, "test://spring.io/upload/index.html", new URLStreamHandler() {
			@Override
			protected URLConnection openConnection(URL u) {
				connections.incrementAndGet();
				return new URLConnection(u) {
					@Override
					public void connect() {
					}
					@Override
					public Object getContent() {
						return "content";
					}
					@Override
					public InputStream getInputStream() {
						return new ByteArrayInputStream(new byte[0]);
					}
				};
			}
		});

		BeanWrapper accessor = createAccessor(url);
		assertTrue(accessor.isReadableProperty("protocol"));
		assertEquals("test", accessor.getPropertyValue("protocol"));
		assertEquals("spring.io", accessor.getPropertyValue("host"));
		assertFalse(accessor.isReadableProperty("content"));
		try {
			accessor.getPropertyValue("content");
			fail("Should have thrown NotReadablePropertyException");
		}
		catch (NotReadablePropertyException ex) {
			// expected
		}
		assertEquals(0, connections.get());

		accessor = createAccessor(new UrlResource(url));
		assertEquals("spring.io", accessor.getPropertyValue("URL.host"));
		assertEquals("/upload/index.html", accessor.getPropertyValue("URL.file"));
		assertFalse(accessor.isReadableProperty("URL.content"));
		assertFalse(accessor.isReadableProperty("inputStream"));
		try {
			accessor.setPropertyValue("URL.content.bytes", "x");
			fail("Should have thrown NotWritablePropertyException");
		}
		catch (NotWritablePropertyException ex) {
			// expected
		}
		try {
			accessor.setPropertyValue("inputStream.mark", "1");
			fail("Should have thrown NotWritablePropertyException");
		}
		catch (NotWritablePropertyException ex) {
			// expected
		}

		// Lenient binding (as performed by a DataBinder ignoring unknown fields)
		// must not resolve the URL content or open the resource's InputStream
		MutablePropertyValues pvs = new MutablePropertyValues();
		pvs.add("URL.content.bytes", "x");
		pvs.add("inputStream.mark", "1");
		accessor.setPropertyValues(pvs, true);
		assertEquals(0, connections.get());
	}

	@Test
	public void readOnlyCloseablePropertiesNotExposed() {
		UploadForm target = new UploadForm();
		target.setFile(new UploadedFile());
		BeanWrapper accessor = createAccessor(target);

		assertTrue(accessor.isReadableProperty("file"));
		assertTrue(accessor.isWritableProperty("file"));
		assertTrue(accessor.isReadableProperty("file.name"));
		assertEquals("upload.txt", accessor.getPropertyValue("file.name"));
		assertTrue(accessor.isReadableProperty("file.size"));
		assertEquals(4L, accessor.getPropertyValue("file.size"));

		// Read-only Closeable properties (e.g. MultipartFile/Part.getInputStream()) are not exposed
		assertFalse(accessor.isReadableProperty("file.inputStream"));
		assertFalse(accessor.isReadableProperty("file.inputStream.mark"));
		assertFalse(accessor.isWritableProperty("file.inputStream.mark"));
		assertFalse(accessor.isReadableProperty("file.reader"));
		try {
			accessor.getPropertyValue("file.inputStream");
			fail("Should have thrown NotReadablePropertyException");
		}
		catch (NotReadablePropertyException ex) {
			// expected
		}
		try {
			accessor.setPropertyValue("file.inputStream.mark", "1");
			fail("Should have thrown NotWritablePropertyException");
		}
		catch (NotWritablePropertyException ex) {
			// expected
		}
		assertEquals(0, target.getFile().getOpenCount());

		// Lenient binding (as performed by a DataBinder ignoring unknown fields)
		// must skip these paths instead of opening the underlying streams
		MutablePropertyValues pvs = new MutablePropertyValues();
		for (int i = 0; i < 10; i++) {
			pvs.add("file.inputStream.mark" + i, "1");
			pvs.add("file.reader.ready" + i, "true");
		}
		accessor.setPropertyValues(pvs, true);
		assertEquals(0, target.getFile().getOpenCount());

		// Writable Closeable properties remain available for binding
		StreamHolder holder = new StreamHolder();
		accessor = createAccessor(holder);
		assertTrue(accessor.isReadableProperty("inputStream"));
		assertTrue(accessor.isWritableProperty("inputStream"));
		InputStream is = new ByteArrayInputStream(new byte[0]);
		accessor.setPropertyValue("inputStream", is);
		assertSame(is, holder.getInputStream());
		assertSame(is, accessor.getPropertyValue("inputStream"));
	}

	@Test
	public void readOnlyClassLoaderAndProtectionDomainPropertiesNotExposed() {
		ClassLoaderHolder target = new ClassLoaderHolder();
		BeanWrapper accessor = createAccessor(target);

		assertTrue(accessor.isReadableProperty("name"));
		assertEquals("holder", accessor.getPropertyValue("name"));
		assertEquals(String.class, accessor.getPropertyType("name"));

		assertFalse(accessor.isReadableProperty("classLoader"));
		assertFalse(accessor.isReadableProperty("classLoader.marker"));
		assertFalse(accessor.isWritableProperty("classLoader.marker"));
		assertFalse(accessor.isReadableProperty("protectionDomain"));
		assertFalse(accessor.isReadableProperty("protectionDomain.classLoader"));

		// Class-typed properties only expose the name variants of the Class object
		assertTrue(accessor.isReadableProperty("type.name"));
		assertTrue(accessor.isReadableProperty("type.simpleName"));
		assertEquals(TestBean.class.getName(), accessor.getPropertyValue("type.name"));
		assertFalse(accessor.isReadableProperty("type.classLoader"));
		assertFalse(accessor.isReadableProperty("type.protectionDomain"));
		assertFalse(accessor.isReadableProperty("type.package"));
		assertFalse(accessor.isReadableProperty("class.package"));
		assertFalse(accessor.isReadableProperty("class.protectionDomain"));
	}

	@Test
	public void classLoaderManipulationThroughPropertyPathsRejected() {
		ClassLoaderHolder target = new ClassLoaderHolder();
		BeanWrapper accessor = createAccessor(target);

		try {
			// CVE-2022-22965 payload shape: Class.getModule().getClassLoader() on JDK 9+
			accessor.setPropertyValue("class.module.classLoader.resources.context.parent.pipeline.first.pattern", "x");
			fail("Should have thrown NotWritablePropertyException");
		}
		catch (NotWritablePropertyException ex) {
			// expected
		}
		try {
			accessor.setPropertyValue("classLoader.marker", "pwned");
			fail("Should have thrown NotWritablePropertyException");
		}
		catch (NotWritablePropertyException ex) {
			// expected
		}
		assertNull(target.getClassLoader().getMarker());

		// Lenient binding (as performed by a DataBinder ignoring unknown fields)
		// must skip these paths instead of reaching into the ClassLoader
		MutablePropertyValues pvs = new MutablePropertyValues();
		pvs.add("class.module.classLoader.defaultAssertionStatus", "true");
		pvs.add("class.package.name", "x");
		pvs.add("classLoader.marker", "pwned");
		pvs.add("protectionDomain.classLoader.marker", "pwned");
		accessor.setPropertyValues(pvs, true);
		assertNull(target.getClassLoader().getMarker());
	}

	@Test
	public void getPropertyWithOptional() {
		GetterWithOptional target = new GetterWithOptional();
		TestBean tb = new TestBean("x");
		BeanWrapper accessor = createAccessor(target);

		accessor.setPropertyValue("object", tb);
		assertSame(tb, target.value);
		assertSame(tb, target.getObject().get());
		assertSame(tb, ((Optional<String>) accessor.getPropertyValue("object")).get());
		assertEquals("x", target.value.getName());
		assertEquals("x", target.getObject().get().getName());
		assertEquals("x", accessor.getPropertyValue("object.name"));

		accessor.setPropertyValue("object.name", "y");
		assertSame(tb, target.value);
		assertSame(tb, target.getObject().get());
		assertSame(tb, ((Optional<String>) accessor.getPropertyValue("object")).get());
		assertEquals("y", target.value.getName());
		assertEquals("y", target.getObject().get().getName());
		assertEquals("y", accessor.getPropertyValue("object.name"));
	}

	@Test
	public void getPropertyWithOptionalAndAutoGrow() {
		GetterWithOptional target = new GetterWithOptional();
		BeanWrapper accessor = createAccessor(target);
		accessor.setAutoGrowNestedPaths(true);

		accessor.setPropertyValue("object.name", "x");
		assertEquals("x", target.value.getName());
		assertEquals("x", target.getObject().get().getName());
		assertEquals("x", accessor.getPropertyValue("object.name"));
	}


	@SuppressWarnings("unused")
	private static class GetterBean {

		private String name;

		public void setName(String name) {
			this.name = name;
		}

		public String getName() {
			if (this.name == null) {
				throw new RuntimeException("name property must be set");
			}
			return name;
		}
	}

	@SuppressWarnings("unused")
	private static class IntelliBean {

		public void setName(String name) {
		}

		public void setMyString(String string) {
		}

		public void setMyStrings(String string) {
		}

		public void setMyStriNg(String string) {
		}

		public void setMyStringss(String string) {
		}
	}


	@SuppressWarnings("serial")
	public static class TypedReadOnlyMap extends ReadOnlyMap<String, TestBean> {

		public TypedReadOnlyMap() {
		}

		public TypedReadOnlyMap(Map<? extends String, ? extends TestBean> map) {
			super(map);
		}
	}


	public static class TypedReadOnlyMapClient {

		public void setMap(TypedReadOnlyMap map) {
		}
	}


	public static class PropertyTypeMismatch {

		public String value;

		public void setObject(String object) {
			this.value = object;
		}

		public Integer getObject() {
			return (this.value != null ? this.value.length() : null);
		}
	}


	public static class ClassLoaderHolder {

		private final RecordingClassLoader classLoader = new RecordingClassLoader(getClass().getClassLoader());

		public String getName() {
			return "holder";
		}

		public Class<?> getType() {
			return TestBean.class;
		}

		public RecordingClassLoader getClassLoader() {
			return this.classLoader;
		}

		public ProtectionDomain getProtectionDomain() {
			return getClass().getProtectionDomain();
		}
	}


	public static class RecordingClassLoader extends ClassLoader {

		private String marker;

		public RecordingClassLoader(ClassLoader parent) {
			super(parent);
		}

		public String getMarker() {
			return this.marker;
		}

		public void setMarker(String marker) {
			this.marker = marker;
		}
	}


	public static class UploadForm {

		private UploadedFile file;

		public UploadedFile getFile() {
			return this.file;
		}

		public void setFile(UploadedFile file) {
			this.file = file;
		}
	}


	public static class UploadedFile {

		private int openCount;

		public String getName() {
			return "upload.txt";
		}

		public long getSize() {
			return 4;
		}

		public InputStream getInputStream() {
			this.openCount++;
			return new ByteArrayInputStream(new byte[] {'t', 'e', 's', 't'});
		}

		public Reader getReader() {
			this.openCount++;
			return new StringReader("test");
		}

		public int getOpenCount() {
			return this.openCount;
		}
	}


	public static class StreamHolder {

		private InputStream inputStream;

		public InputStream getInputStream() {
			return this.inputStream;
		}

		public void setInputStream(InputStream inputStream) {
			this.inputStream = inputStream;
		}
	}


	public static class ActiveResource implements AutoCloseable {

		public ActiveResource getResource() {
			return this;
		}

		@Override
		public void close() throws Exception {
		}
	}


	public static class GetterWithOptional {

		public TestBean value;

		public void setObject(TestBean object) {
			this.value = object;
		}

		public Optional<TestBean> getObject() {
			return Optional.ofNullable(this.value);
		}
	}

}
