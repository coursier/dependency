package dependency

import com.eed3si9n.expecty.Expecty.expect

class ToStringTests extends munit.FunSuite {

  test("simple module") {
    val mod      = Module("org", "name")
    val str      = mod.render
    val expected = "org:name"
    expect(str == expected)
  }

  test("scala module") {
    val mod      = ScalaModule("org", "name")
    val str      = mod.render
    val expected = "org::name"
    expect(str == expected)
  }

  test("scala module platform") {
    val mod      = ScalaModule("org", "name", fullCrossVersion = false, platform = true)
    val str      = mod.render
    val expected = "org::name:"
    expect(str == expected)
  }

  test("scala module full cross-version") {
    val mod      = ScalaModule("org", "name", fullCrossVersion = true)
    val str      = mod.render
    val expected = "org:::name"
    expect(str == expected)
  }

  test("simple dependency") {
    val dep      = Dependency("org", "name", "1.2")
    val str      = dep.render
    val expected = "org:name:1.2"
    expect(str == expected)
  }

  test("scala dependency") {
    val dep      = ScalaDependency("org", "name", "1.2")
    val str      = dep.render
    val expected = "org::name:1.2"
    expect(str == expected)
  }

  test("dependency with excludes") {
    val dep = Dependency("org", "name", "1.2").copy(
      exclude = CovariantSet(ScalaModule("fu", "ba"), Module("aa", "*"))
    )
    val str      = dep.render
    val expected = "org:name:1.2,exclude=aa%*,exclude=fu%%ba"
    expect(str == expected)
  }

  test("dependency with params") {
    val dep = Dependency("org", "name", "1.2").copy(
      userParams = Seq(
        "intransitive" -> None,
        "aa"           -> Some("bb")
      )
    )
    val str      = dep.render
    val expected = "org:name:1.2,aa=bb,intransitive"
    expect(str == expected)
  }

  test("scala module platform with attributes") {
    val mod = ScalaModule(
      "org",
      "name",
      fullCrossVersion = false,
      platform = true,
      attributes = Map("a" -> "b")
    )
    val str      = mod.render
    val expected = "org::name;a=b:"
    expect(str == expected)
    expect(parser.ModuleParser.parse(str) == Right(mod))
  }

  test("scala dependency platform with attributes") {
    val mod = ScalaModule(
      "org",
      "name",
      fullCrossVersion = true,
      platform = true,
      attributes = Map("a" -> "b")
    )
    val dep      = ScalaDependency(mod, "1.2")
    val str      = dep.render
    val expected = "org:::name;a=b::1.2"
    expect(str == expected)
    expect(parser.DependencyParser.parse(str) == Right(dep))
  }

  test("dependency with inline configuration") {
    for (
      input <-
        Seq("org:name:1.2:runtime", "org:name:1.2:runtime,intransitive", "org:name: :runtime")
    ) {
      val dep = parser.DependencyParser.parse(input).toOption.get
      val str = dep.render
      expect(str == input)
      expect(parser.DependencyParser.parse(str) == Right(dep))
    }
  }

  test("dependency with inline configuration that can't be inlined") {
    val dep = Dependency("org", "name", "1.2").copy(
      userParams = Seq(
        DependencyLike.inlineConfigurationParam -> Some("a"),
        DependencyLike.inlineConfigurationParam -> Some("b")
      )
    )
    val str      = dep.render
    val expected = "org:name:1.2,$inlineConfiguration=a,$inlineConfiguration=b"
    expect(str == expected)
  }

}
