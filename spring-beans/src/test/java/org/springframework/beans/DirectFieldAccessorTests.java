/*
 * Copyright 2002-2015 the original author or authors.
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

import java.util.List;

import org.junit.Test;

import org.springframework.tests.sample.beans.TestBean;
import org.springframework.util.AutoPopulatingList;

import static org.hamcrest.Matchers.*;
import static org.junit.Assert.*;

/**
 * Specific {@link DirectFieldAccessor} tests.
 *
 * @author Jose Luis Martin
 * @author Chris Beams
 * @@author Stephane Nicoll
 */
public class DirectFieldAccessorTests extends AbstractPropertyAccessorTests {

	@Override
	protected DirectFieldAccessor createAccessor(Object target) {
		return new DirectFieldAccessor(target);
	}


	@Test
	public void withShadowedField() throws Exception {
		@SuppressWarnings("serial")
		TestBean target = new TestBean() {
			@SuppressWarnings("unused")
			StringBuilder name = new StringBuilder();
		};

		DirectFieldAccessor dfa = createAccessor(target);
		assertEquals(StringBuilder.class, dfa.getPropertyType("name"));
	}

	@Test
	public void setPropertyValueAutoPopulatingRawListWithinLimitForNestedPath() {
		RawListHolder target = new RawListHolder();
		DirectFieldAccessor dfa = createAccessor(target);
		dfa.setAutoGrowNestedPaths(true);
		dfa.setPropertyValue("items[1].name", "test");
		assertEquals(2, target.items.size());
		assertThat(target.items.get(1), instanceOf(TestBean.class));
		assertEquals("test", ((TestBean) target.items.get(1)).getName());
	}

	@Test
	public void setPropertyValueAutoPopulatingRawListWithinDefaultLimitForNestedPath() {
		RawListHolder target = new RawListHolder();
		DirectFieldAccessor dfa = createAccessor(target);
		dfa.setAutoGrowNestedPaths(true);
		dfa.setPropertyValue("items[255].name", "test");
		assertEquals(256, target.items.size());
		assertThat(target.items.get(255), instanceOf(TestBean.class));
		assertEquals("test", ((TestBean) target.items.get(255)).getName());
	}

	@Test
	public void setPropertyValueAutoPopulatingRawListFailsAgainstDefaultLimit256ForNestedPath() {
		RawListHolder target = new RawListHolder();
		DirectFieldAccessor dfa = createAccessor(target);
		dfa.setAutoGrowNestedPaths(true);
		try {
			dfa.setPropertyValue("items[256].name", "test");
			fail("Should have thrown InvalidPropertyException");
		}
		catch (InvalidPropertyException ex) {
			// expected
			assertThat(ex.getMessage(), containsString("Cannot get element with index 256 from List of size 0"));
		}
		assertTrue(target.items.isEmpty());
	}

	@Test
	public void setPropertyValueAutoPopulatingRawListFailsAgainstDefaultLimitForNestedPath() {
		RawListHolder target = new RawListHolder();
		DirectFieldAccessor dfa = createAccessor(target);
		dfa.setAutoGrowNestedPaths(true);
		try {
			dfa.setPropertyValue("items[2000000000].name", "test");
			fail("Should have thrown InvalidPropertyException");
		}
		catch (InvalidPropertyException ex) {
			// expected
			assertThat(ex.getMessage(), containsString("Cannot get element with index 2000000000 from List of size 0"));
		}
		assertTrue(target.items.isEmpty());
	}


	@SuppressWarnings("rawtypes")
	private static class RawListHolder {

		private List items = new AutoPopulatingList<TestBean>(TestBean.class);
	}

}
