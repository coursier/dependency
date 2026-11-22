package dependency
package parser

import com.eed3si9n.expecty.Expecty.expect

class DependencyParserTests extends munit.FunSuite {

  test("simple") {
    val res      = DependencyParser.parse("org:name:1.2")
    val expected = Right(Dependency("org", "name", "1.2"))
    expect(res == expected)
  }

  test("scala") {
    val res      = DependencyParser.parse("org::name:1.2")
    val expected = Right(ScalaDependency("org", "name", "1.2"))
    expect(res == expected)
  }

  test("scala full cross-version") {
    val res      = DependencyParser.parse("org:::name:1.2")
    val expected =
      Right(ScalaDependency(ScalaModule("org", "name", fullCrossVersion = true), "1.2"))
    expect(res == expected)
  }

  test("scala platform") {
    val res      = DependencyParser.parse("org::name::1.2")
    val expected = Right(ScalaDependency(
      ScalaModule("org", "name", fullCrossVersion = false, platform = true),
      "1.2"
    ))
    expect(res == expected)
  }

  test("scala platform full cross-version") {
    val res      = DependencyParser.parse("org:::name::1.2")
    val expected = Right(ScalaDependency(
      ScalaModule("org", "name", fullCrossVersion = true, platform = true),
      "1.2"
    ))
    expect(res == expected)
  }

  test("scala with attributes") {
    val res      = DependencyParser.parse("org::name;scala=2.12;sbt=1.0:1.2")
    val expected = Right(ScalaDependency(
      ScalaModule("org", "name").copy(attributes = Map("scala" -> "2.12", "sbt" -> "1.0")),
      "1.2"
    ))
    expect(res == expected)
  }

  test("attributes") {
    val res      = DependencyParser.parse("org:name;scala=2.12;sbt=1.0:1.2")
    val expected = Right(Dependency(
      Module("org", "name").copy(attributes = Map("scala" -> "2.12", "sbt" -> "1.0")),
      "1.2"
    ))
    expect(res == expected)
  }

  test("exclude") {
    val res      = DependencyParser.parse("org:name:1.2,exclude=fu%ba")
    val expected =
      Right(Dependency("org", "name", "1.2").copy(exclude = CovariantSet(Module("fu", "ba"))))
    expect(res == expected)
  }

  test("scala exclude") {
    val res      = DependencyParser.parse("org:name:1.2,exclude=fu%%ba")
    val expected =
      Right(Dependency("org", "name", "1.2").copy(exclude = CovariantSet(ScalaModule("fu", "ba"))))
    expect(res == expected)
  }

  test("several exclude") {
    val res      = DependencyParser.parse("org:name:1.2,exclude=fu%ba,exclude=aa%%aa-1")
    val expected = Right(Dependency("org", "name", "1.2").copy(exclude =
      CovariantSet(Module("fu", "ba"), ScalaModule("aa", "aa-1"))
    ))
    expect(res == expected)
  }

  test("param") {
    val res      = DependencyParser.parse("org:name:1.2,something=ba")
    val expected =
      Right(Dependency("org", "name", "1.2").copy(userParams = Seq("something" -> Some("ba"))))
    expect(res == expected)
  }

  test("no-value param") {
    val res      = DependencyParser.parse("org:name:1.2,something")
    val expected =
      Right(Dependency("org", "name", "1.2").copy(userParams = Seq("something" -> None)))
    expect(res == expected)
  }

  test("multiple same key params") {
    val res      = DependencyParser.parse("org:name:1.2,something=a,something,something=b")
    val expected = Right(Dependency("org", "name", "1.2").copy(
      userParams = Seq(
        "something" -> Some("a"),
        "something" -> None,
        "something" -> Some("b")
      )
    ))
    expect(res == expected)
  }

  test("scala + params + exclusions") {
    val res =
      DependencyParser.parse("org:::name::1.2,intransitive,exclude=foo%*,exclude=comp%%*,url=aaaa")
    val expected = Right(
      ScalaDependency(ScalaModule("org", "name", fullCrossVersion = true, platform = true), "1.2")
        .copy(
          exclude = CovariantSet(
            Module("foo", "*"),
            ScalaModule("comp", "*")
          ),
          userParams = Seq(
            "intransitive" -> None,
            "url"          -> Some("aaaa")
          )
        )
    )
    expect(res == expected)
  }

  test("inline config") {
    val res      = DependencyParser.parse("org:name:1.2:runtime")
    val expected = Right(
      Dependency("org", "name", "1.2").copy(
        userParams = Seq(
          "$inlineConfiguration" -> Some("runtime")
        )
      )
    )
    expect(res == expected)
  }
  test("inline config with param") {
    val res      = DependencyParser.parse("org:name:1.2:runtime,something=ba")
    val expected = Right(
      Dependency("org", "name", "1.2").copy(
        userParams = Seq(
          "something"            -> Some("ba"),
          "$inlineConfiguration" -> Some("runtime")
        )
      )
    )
    expect(res == expected)
  }

  test("reject slash in org") {
    val res = DependencyParser.parse("o/rg::name:1.2")
    expect(res.isLeft)
  }
  test("reject backslash in org") {
    val res = DependencyParser.parse("o\\rg::name:1.2")
    expect(res.isLeft)
  }
  test("reject slash in name") {
    val res = DependencyParser.parse("org::/name:1.2")
    expect(res.isLeft)
  }
  test("reject backslash in name") {
    val res = DependencyParser.parse("org::\\name:1.2")
    expect(res.isLeft)
  }
  test("reject slash in version") {
    val res = DependencyParser.parse("org::name:1./2")
    expect(res.isLeft)
  }
  test("reject backslash in version") {
    val res = DependencyParser.parse("org::name:1.\\2")
    expect(res.isLeft)
  }

  test("empty params") {
    expect(DependencyParser.parse("org:name,") == Right(Dependency("org", "name", "")))
    expect(DependencyParser.parse("org:name:,") == Right(Dependency("org", "name", "")))
    expect(DependencyParser.parse("org:name:1.2,") == Right(Dependency("org", "name", "1.2")))
    expect(DependencyParser.parse("org:name:[1.0,2.0),") ==
      Right(Dependency("org", "name", "[1.0,2.0)")))
    expect(
      DependencyParser.parse("org:name:1.2,,intransitive,") ==
        Right(Dependency("org", "name", "1.2").copy(userParams = Seq("intransitive" -> None)))
    )
  }

  test("reject invalid characters in exclusions") {
    expect(DependencyParser.parse("org:name:1.2,exclude=o/rg%name").isLeft)
    expect(DependencyParser.parse("org:name:1.2,exclude=org%n\\ame").isLeft)
    expect(DependencyParser.parse("org:name:1.2,exclude=org%%n/ame").isLeft)
  }

  test("exclusions round-trip") {
    val exclusions = Seq[AnyModule](
      Module("org", "name"),
      Module("org", "*", Map("k" -> "v")),
      ScalaModule("org", "name"),
      ScalaModule("org", "name", fullCrossVersion = true),
      ScalaModule("org", "name", fullCrossVersion = false, platform = true),
      ScalaModule(
        "org",
        "name",
        fullCrossVersion = true,
        platform = true,
        attributes = Map("k" -> "v")
      )
    )
    for (excl <- exclusions) {
      val dep = DependencyLike(Module("a", "b"), "1.0", CovariantSet(excl))
      val res = DependencyParser.parse(dep.render)
      expect(res == Right(dep))
    }
  }

  test("version interval") {
    val res      = DependencyParser.parse("org:name:[1.0,2.0),intransitive")
    val expected =
      Right(Dependency("org", "name", "[1.0,2.0)").copy(userParams = Seq("intransitive" -> None)))
    expect(res == expected)
  }

  test("union of version intervals") {
    expect(DependencyParser.parse("org:name:(,1.0],[1.2,)") ==
      Right(Dependency("org", "name", "(,1.0],[1.2,)")))
    val res      = DependencyParser.parse("org:name:[1.0,1.1),[1.2,1.3),(1.4,),intransitive")
    val expected = Right(Dependency("org", "name", "[1.0,1.1),[1.2,1.3),(1.4,)").copy(userParams =
      Seq("intransitive" -> None)
    ))
    expect(res == expected)
  }
}
