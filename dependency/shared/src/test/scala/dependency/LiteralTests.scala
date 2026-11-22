package dependency

import com.eed3si9n.expecty.Expecty.expect

class LiteralTests extends munit.FunSuite {

  test("module") {
    val mod      = mod"org:name"
    val expected = Module("org", "name")
    expect(mod == expected)
  }

  test("organization interpolation") {
    val theOrg   = "orgg"
    val mod      = mod"$theOrg:name"
    val expected = Module("orgg", "name")
    expect(mod == expected)
  }

  test("name interpolation") {
    val theName  = "name"
    val mod      = mod"org:$theName"
    val expected = Module("org", "name")
    expect(mod == expected)
  }

  test("scala name interpolation") {
    val theName  = "name"
    val mod      = mod"org::$theName"
    val expected = ScalaModule("org", "name")
    expect(mod == expected)
  }

  test("name mixed literal and interpolation") {
    val theName  = "Name"
    val mod      = mod"org:nameIs$theName"
    val expected = Module("org", "nameIsName")
    expect(mod == expected)
  }

  test("scala module") {
    val mod      = mod"org::name"
    val expected = ScalaModule("org", "name")
    expect(mod == expected)
  }

  test("scala module full cross-version") {
    val mod      = mod"org:::name"
    val expected = ScalaModule("org", "name", fullCrossVersion = true)
    expect(mod == expected)
  }

  test("dependency") {
    val mod      = dep"org:name:1.2"
    val expected = Dependency("org", "name", "1.2")
    expect(mod == expected)
  }

  test("scala dependency") {
    val mod      = dep"org::name:1.2"
    val expected = ScalaDependency("org", "name", "1.2")
    expect(mod == expected)
  }

  test("scala dependency full cross-version") {
    val mod      = dep"org:::name:1.2"
    val expected = ScalaDependency(ScalaModule("org", "name", fullCrossVersion = true), "1.2")
    expect(mod == expected)
  }

  test("exclude interpolation") {
    val exclName = "ba"
    val dep      = dep"org:name:1.2,exclude=fu%$exclName"
    val expected = Dependency("org", "name", "1.2").copy(
      exclude = CovariantSet(Module("fu", "ba"))
    )
    expect(dep == expected)
  }

  test("dependency interpolation") {
    val org      = "org.org"
    val name     = "name-name"
    val version  = "123-version"
    val dep      = dep"$org::$name:$version"
    val expected = Dependency(org, name, version)
    expect(dep.name == expected.name)
    expect(dep.organization == expected.organization)
    expect(dep.version == expected.version)
  }

  test("other dependency interpolation") {
    val org      = "org.org"
    val name     = "name"
    val version  = "123-version"
    val dep      = dep"$org::$name-$name:$version"
    val expected = Dependency(org, s"$name-$name", version)
    expect(dep.name == expected.name)
    expect(dep.organization == expected.organization)
    expect(dep.version == expected.version)
  }

  test("params order") {
    val depWithParams = dep"io.get-coursier::coursier:2.0.6,url=https://dl.cs/cs.jar,intransitive"
    assert(depWithParams.userParams ==
      Seq("url" -> Some("https://dl.cs/cs.jar"), "intransitive" -> None))
  }

  test("non-String interpolated values are rejected") {
    val ver = Some("1.2")
    val num = 2
    assert(compileErrors("""dep"org:name:$ver"""").nonEmpty)
    assert(compileErrors("""dep"org:name:1.$num"""").nonEmpty)
    assert(compileErrors("""mod"org:$ver"""").nonEmpty)
    assert(compileErrors("""mod"org:name$num"""").nonEmpty)
    // sanity check: the same snippets compile fine with String values
    assert(compileErrors("""dep"org:name:${ver.get}"""").isEmpty)
    assert(compileErrors("""mod"org:name${num.toString}"""").isEmpty)
  }

  test("interpolated values are evaluated once") {
    var orgCount, nameCount, verCount = 0
    val dep0 = dep"${orgCount += 1; "org"}:${nameCount += 1; "name"}:${verCount += 1; "1.0"}"
    expect(dep0 == Dependency("org", "name", "1.0"))
    expect(orgCount == 1)
    expect(nameCount == 1)
    expect(verCount == 1)

    var count = 0
    val mod0 = mod"org:${count += 1; "name"}"
    expect(mod0 == Module("org", "name"))
    expect(count == 1)
  }

  test("error messages show interpolated values as code") {
    val theOrg    = "org"
    val modErrors = compileErrors("""mod"$theOrg"""")
    assert(modErrors.contains("malformed module: ${theOrg}"), modErrors)
    val depErrors = compileErrors("""dep"$theOrg"""")
    assert(depErrors.contains("malformed module: ${theOrg}"), depErrors)
  }

  test("reject wrong number of interpolated values") {
    assert(compileErrors("""StringContext("org:name").mod("extra")""").nonEmpty)
    assert(compileErrors("""StringContext("org:", "").mod()""").nonEmpty)
    assert(compileErrors("""StringContext("org:name:1.0").dep("extra")""").nonEmpty)
    assert(compileErrors("""StringContext("org:name:", "").dep()""").nonEmpty)
    // sanity check
    assert(compileErrors("""StringContext("org:", "").mod("name")""").isEmpty)
  }

  test("reject null interpolated values") {
    val nullStr: String = null
    def checkThrows(f: => Any): Unit = {
      val e = intercept[IllegalArgumentException](f)
      assert(e.getMessage.contains("${nullStr}"), e.getMessage)
    }
    checkThrows(dep"org:name:$nullStr")
    checkThrows(dep"org:name:1.$nullStr")
    checkThrows(dep"org:name:1.0,classifier=$nullStr")
    checkThrows(dep"org:name:1.0,exclude=org%$nullStr")
    checkThrows(mod"$nullStr:name")
    checkThrows(mod"org:name;a=$nullStr")
  }
}
