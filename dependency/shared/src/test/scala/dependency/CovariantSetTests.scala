package dependency

import com.eed3si9n.expecty.Expecty.expect

class CovariantSetTests extends munit.FunSuite {

  test("equal sets have the same hash code") {
    val a = CovariantSet(Module("org", "a"), Module("org", "b"))
    val b = CovariantSet(Module("org", "b"), Module("org", "a"))
    expect(a == b)
    expect(a.hashCode == b.hashCode)
    expect(CovariantSet.empty[Module].hashCode == CovariantSet.empty[Module].hashCode)
  }

  test("dependencies in hash-based collections") {
    val deps = (1 to 10).map(i => Dependency("org", s"name$i", "1.0"))
    expect(deps.toSet.contains(Dependency("org", "name1", "1.0")))
    expect(List(Dependency("org", "name", "1.0"), Dependency("org", "name", "1.0")).distinct.size ==
      1)
  }
}
