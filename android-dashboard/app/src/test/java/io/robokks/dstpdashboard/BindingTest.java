package io.robokks.dstpdashboard;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;
public class BindingTest {
 @Test public void allSix(){assertEquals(1.5,Binding.select(1.5,-1,"Numeric"));assertEquals("Run",Binding.select("Run",-1,"Text"));assertEquals(true,Binding.select(true,-1,"LED"));assertEquals(2.5,Binding.select(Arrays.asList(1.5,2.5),1,"Numeric"));assertEquals("B",Binding.select(Arrays.asList("A","B"),1,"Text"));assertEquals(false,Binding.select(Arrays.asList(true,false),1,"LED"));}
 @Test public void sharedTag(){List<Double> a=Arrays.asList(1500.0,320.5);assertEquals(1500.0,Binding.select(a,0,"Numeric"));assertEquals(320.5,Binding.select(a,1,"Gauge"));assertSame(a,Binding.select(a,-1,"Array"));}
 @Test(expected=IllegalArgumentException.class) public void bounds(){Binding.select(Arrays.asList(1.0),1,"Numeric");}
 @Test(expected=IllegalArgumentException.class) public void scalarIndex(){Binding.select(true,0,"LED");}
 @Test(expected=IllegalArgumentException.class) public void wrongType(){Binding.select(Arrays.asList("1"),0,"LED");}
 @Test(expected=IllegalArgumentException.class) public void missingIndex(){Binding.select(Arrays.asList(true),-1,"LED");}
 @Test(expected=IllegalArgumentException.class) public void empty(){Binding.select(Collections.emptyList(),0,"Text");}
}
