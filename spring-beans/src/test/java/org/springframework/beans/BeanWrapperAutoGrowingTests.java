/*
 * Copyright 2002-2014 the original author or authors.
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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.Before;
import org.junit.Test;

import org.springframework.util.AutoPopulatingList;

import static org.hamcrest.Matchers.*;
import static org.junit.Assert.*;

/**
 * @author Keith Donald
 * @author Juergen Hoeller
 */
public class BeanWrapperAutoGrowingTests {

	private final Bean bean = new Bean();

	private final BeanWrapperImpl wrapper = new BeanWrapperImpl(bean);


	@Before
	public void setUp() {
		wrapper.setAutoGrowNestedPaths(true);
	}


	@Test
	public void getPropertyValueNullValueInNestedPath() {
		assertNull(wrapper.getPropertyValue("nested.prop"));
	}

	@Test
	public void setPropertyValueNullValueInNestedPath() {
		wrapper.setPropertyValue("nested.prop", "test");
		assertEquals("test", bean.getNested().getProp());
	}

	@Test(expected = NullValueInNestedPathException.class)
	public void getPropertyValueNullValueInNestedPathNoDefaultConstructor() {
		wrapper.getPropertyValue("nestedNoConstructor.prop");
	}

	@Test
	public void getPropertyValueAutoGrowArray() {
		assertNotNull(wrapper.getPropertyValue("array[0]"));
		assertEquals(1, bean.getArray().length);
		assertThat(bean.getArray()[0], instanceOf(Bean.class));
	}

	@Test
	public void setPropertyValueAutoGrowArray() {
		wrapper.setPropertyValue("array[0].prop", "test");
		assertEquals("test", bean.getArray()[0].getProp());
	}

	@Test
	public void getPropertyValueAutoGrowArrayBySeveralElements() {
		assertNotNull(wrapper.getPropertyValue("array[4]"));
		assertEquals(5, bean.getArray().length);
		assertThat(bean.getArray()[0], instanceOf(Bean.class));
		assertThat(bean.getArray()[1], instanceOf(Bean.class));
		assertThat(bean.getArray()[2], instanceOf(Bean.class));
		assertThat(bean.getArray()[3], instanceOf(Bean.class));
		assertThat(bean.getArray()[4], instanceOf(Bean.class));
		assertNotNull(wrapper.getPropertyValue("array[0]"));
		assertNotNull(wrapper.getPropertyValue("array[1]"));
		assertNotNull(wrapper.getPropertyValue("array[2]"));
		assertNotNull(wrapper.getPropertyValue("array[3]"));
	}

	@Test
	public void getPropertyValueAutoGrowMultiDimensionalArray() {
		assertNotNull(wrapper.getPropertyValue("multiArray[0][0]"));
		assertEquals(1, bean.getMultiArray()[0].length);
		assertThat(bean.getMultiArray()[0][0], instanceOf(Bean.class));
	}

	@Test
	public void getPropertyValueAutoGrowList() {
		assertNotNull(wrapper.getPropertyValue("list[0]"));
		assertEquals(1, bean.getList().size());
		assertThat(bean.getList().get(0), instanceOf(Bean.class));
	}

	@Test
	public void setPropertyValueAutoGrowList() {
		wrapper.setPropertyValue("list[0].prop", "test");
		assertEquals("test", bean.getList().get(0).getProp());
	}

	@Test
	public void getPropertyValueAutoGrowListBySeveralElements() {
		assertNotNull(wrapper.getPropertyValue("list[4]"));
		assertEquals(5, bean.getList().size());
		assertThat(bean.getList().get(0), instanceOf(Bean.class));
		assertThat(bean.getList().get(1), instanceOf(Bean.class));
		assertThat(bean.getList().get(2), instanceOf(Bean.class));
		assertThat(bean.getList().get(3), instanceOf(Bean.class));
		assertThat(bean.getList().get(4), instanceOf(Bean.class));
		assertNotNull(wrapper.getPropertyValue("list[0]"));
		assertNotNull(wrapper.getPropertyValue("list[1]"));
		assertNotNull(wrapper.getPropertyValue("list[2]"));
		assertNotNull(wrapper.getPropertyValue("list[3]"));
	}

	@Test
	public void getPropertyValueAutoGrowListFailsAgainstLimit() {
		wrapper.setAutoGrowCollectionLimit(2);
		try {
			assertNotNull(wrapper.getPropertyValue("list[4]"));
			fail("Should have thrown InvalidPropertyException");
		}
		catch (InvalidPropertyException ex) {
			// expected
			assertThat(ex.getMessage(), containsString("Invalid property 'list[4]'"));
			assertThat(ex.getMessage(), containsString("Cannot get element with index 4 from List of size 0"));
		}
	}

	@Test
	public void getPropertyValueSelfPopulatingListWorksWithinLimit() {
		bean.setList(new SelfPopulatingList());
		assertThat(wrapper.getPropertyValue("list[2]"), instanceOf(Bean.class));
		assertEquals(3, bean.getList().size());
		for (Bean entry : bean.getList()) {
			assertThat(entry, instanceOf(Bean.class));
		}
	}

	@Test
	public void getPropertyValueSelfPopulatingListFailsAgainstLimit() {
		bean.setList(new SelfPopulatingList());
		wrapper.setAutoGrowCollectionLimit(2);
		try {
			wrapper.getPropertyValue("list[4]");
			fail("Should have thrown InvalidPropertyException");
		}
		catch (InvalidPropertyException ex) {
			// expected
			assertThat(ex.getMessage(), containsString("Cannot get element with index 4 from List of size 0"));
			assertEquals(0, bean.getList().size());
		}
	}

	@Test
	public void setPropertyValueSelfPopulatingListFailsAgainstLimitForNestedPath() {
		bean.setList(new SelfPopulatingList());
		wrapper.setAutoGrowCollectionLimit(2);
		try {
			wrapper.setPropertyValue("list[4].prop", "test");
			fail("Should have thrown InvalidPropertyException");
		}
		catch (InvalidPropertyException ex) {
			// expected
			assertEquals(0, bean.getList().size());
		}
	}

	@Test  // gh-37634
	public void getPropertyValueSelfPopulatingRawListWorksWithinLimit() {
		bean.setRawList(new SelfPopulatingList());
		wrapper.setAutoGrowCollectionLimit(3);
		assertThat(wrapper.getPropertyValue("rawList[2]"), instanceOf(Bean.class));
		List<?> list = bean.getRawList();
		assertEquals(3, list.size());
		for (Object entry : list) {
			assertThat(entry, instanceOf(Bean.class));
		}
	}

	@Test  // gh-37634
	public void getPropertyValueSelfPopulatingRawListFailsWithoutAutoGrow() {
		bean.setRawList(new SelfPopulatingList());
		wrapper.setAutoGrowNestedPaths(false);
		try {
			wrapper.getPropertyValue("rawList[2]");
			fail("Should have thrown InvalidPropertyException");
		}
		catch (InvalidPropertyException ex) {
			// expected
			assertThat(ex.getMessage(), containsString("Cannot get element with index 2 from List of size 0"));
		}
		List<?> list = bean.getRawList();
		assertTrue(list.isEmpty());
	}

	@Test  // gh-37634
	public void getPropertyValueSelfPopulatingRawListFailsAgainstLimit() {
		bean.setRawList(new SelfPopulatingList());
		wrapper.setAutoGrowCollectionLimit(2);
		try {
			wrapper.getPropertyValue("rawList[4]");
			fail("Should have thrown InvalidPropertyException");
		}
		catch (InvalidPropertyException ex) {
			// expected
			assertThat(ex.getMessage(), containsString("Cannot get element with index 4 from List of size 0"));
		}
		List<?> list = bean.getRawList();
		assertTrue(list.isEmpty());
	}

	@Test
	public void getPropertyValueSelfPopulatingRawListWorksWithinDefaultLimit() {
		bean.setRawList(new SelfPopulatingList());
		assertThat(wrapper.getPropertyValue("rawList[255]"), instanceOf(Bean.class));
		List<?> list = bean.getRawList();
		assertEquals(256, list.size());
		for (Object entry : list) {
			assertThat(entry, instanceOf(Bean.class));
		}
	}

	@Test
	public void getPropertyValueSelfPopulatingRawListFailsAgainstDefaultLimit256() {
		bean.setRawList(new SelfPopulatingList());
		try {
			wrapper.getPropertyValue("rawList[256]");
			fail("Should have thrown InvalidPropertyException");
		}
		catch (InvalidPropertyException ex) {
			// expected
			assertThat(ex.getMessage(), containsString("Cannot get element with index 256 from List of size 0"));
		}
		List<?> list = bean.getRawList();
		assertTrue(list.isEmpty());
	}

	@Test
	public void getPropertyValueSelfPopulatingRawListFailsAgainstDefaultLimit() {
		bean.setRawList(new SelfPopulatingList());
		try {
			wrapper.getPropertyValue("rawList[2000000000]");
			fail("Should have thrown InvalidPropertyException");
		}
		catch (InvalidPropertyException ex) {
			// expected
			assertThat(ex.getMessage(), containsString("Cannot get element with index 2000000000 from List of size 0"));
		}
		List<?> list = bean.getRawList();
		assertTrue(list.isEmpty());
	}

	@Test
	public void setPropertyValueAutoPopulatingRawListFailsAgainstDefaultLimitForNestedPath() {
		bean.setRawList(new AutoPopulatingList<Bean>(Bean.class));
		try {
			wrapper.setPropertyValue("rawList[2000000000].prop", "test");
			fail("Should have thrown InvalidPropertyException");
		}
		catch (InvalidPropertyException ex) {
			// expected
			assertThat(ex.getMessage(), containsString("Cannot get element with index 2000000000 from List of size 0"));
		}
		List<?> list = bean.getRawList();
		assertTrue(list.isEmpty());
	}

	@Test  // gh-37634
	public void setPropertyValueAutoPopulatingRawListForNestedPath() {
		bean.setRawList(new AutoPopulatingList<Bean>(Bean.class));
		wrapper.setPropertyValue("rawList[1].prop", "test");
		List<?> list = bean.getRawList();
		assertEquals(2, list.size());
		assertThat(list.get(1), instanceOf(Bean.class));
		assertEquals("test", ((Bean) list.get(1)).getProp());
	}

	@Test
	public void getPropertyValueAutoGrowMultiDimensionalList() {
		assertNotNull(wrapper.getPropertyValue("multiList[0][0]"));
		assertEquals(1, bean.getMultiList().get(0).size());
		assertThat(bean.getMultiList().get(0).get(0), instanceOf(Bean.class));
	}

	@Test(expected = InvalidPropertyException.class)
	public void getPropertyValueAutoGrowRawList() {
		wrapper.getPropertyValue("rawList[0]");
	}

	@Test
	public void setPropertyValueAutoGrowMap() {
		wrapper.setPropertyValue("map[A]", new Bean());
		assertThat(bean.getMap().get("A"), instanceOf(Bean.class));
	}

	@Test
	public void setNestedPropertyValueAutoGrowMap() {
		wrapper.setPropertyValue("map[A].nested", new Bean());
		assertThat(bean.getMap().get("A").getNested(), instanceOf(Bean.class));
	}


	public static class Bean {

		private String prop;

		private Bean nested;

		private NestedNoDefaultConstructor nestedNoConstructor;

		private Bean[] array;

		private Bean[][] multiArray;

		private List<Bean> list;

		private List<List<Bean>> multiList;

		private List rawList;

		private Map<String, Bean> map;

		public String getProp() {
			return prop;
		}

		public void setProp(String prop) {
			this.prop = prop;
		}

		public Bean getNested() {
			return nested;
		}

		public void setNested(Bean nested) {
			this.nested = nested;
		}

		public Bean[] getArray() {
			return array;
		}

		public void setArray(Bean[] array) {
			this.array = array;
		}

		public Bean[][] getMultiArray() {
			return multiArray;
		}

		public void setMultiArray(Bean[][] multiArray) {
			this.multiArray = multiArray;
		}

		public List<Bean> getList() {
			return list;
		}

		public void setList(List<Bean> list) {
			this.list = list;
		}

		public List<List<Bean>> getMultiList() {
			return multiList;
		}

		public void setMultiList(List<List<Bean>> multiList) {
			this.multiList = multiList;
		}

		public NestedNoDefaultConstructor getNestedNoConstructor() {
			return nestedNoConstructor;
		}

		public void setNestedNoConstructor(NestedNoDefaultConstructor nestedNoConstructor) {
			this.nestedNoConstructor = nestedNoConstructor;
		}

		public List getRawList() {
			return rawList;
		}

		public void setRawList(List rawList) {
			this.rawList = rawList;
		}

		public Map<String, Bean> getMap() {
			return map;
		}

		public void setMap(Map<String, Bean> map) {
			this.map = map;
		}
	}


	public static class NestedNoDefaultConstructor {

		private NestedNoDefaultConstructor() {
		}
	}


	/**
	 * A {@link List} implementation that creates elements on demand in {@link #get(int)}
	 * instead of throwing {@link IndexOutOfBoundsException} for out-of-range indexes.
	 *
	 * <p>Used to verify that {@link BeanWrapperImpl} delegates to {@link List#get(int)}
	 * for out-of-bounds indexes only if auto-growing is enabled and the index is
	 * within the configured auto-grow limit.
	 */
	@SuppressWarnings("serial")
	private static class SelfPopulatingList extends ArrayList<Bean> {

		@Override
		public Bean get(int index) {
			while (size() <= index) {
				add(new Bean());
			}
			return super.get(index);
		}
	}

}
