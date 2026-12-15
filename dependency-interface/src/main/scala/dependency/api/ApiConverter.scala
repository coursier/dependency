package dependency.api

object ApiConverter {

  // built by hand, as the collection converters differ between Scala 2.12 and 2.13+
  private def javaMap(map: Map[String, String]): java.util.Map[String, String] = {
    val res = new java.util.LinkedHashMap[String, String]
    for ((k, v) <- map)
      res.put(k, v)
    res
  }
  private def javaSet[T](set: Set[T]): java.util.Set[T] = {
    val res = new java.util.LinkedHashSet[T]
    for (elem <- set)
      res.add(elem)
    res
  }

  // originally adapted from https://github.com/VirtusLab/scala-cli/blob/9283e874966a86861d099273e121fed4b0954b7d/modules/options/src/main/scala/scala/build/internals/Util.scala#L33-L40
  // and https://github.com/VirtusLab/scala-cli/blob/9283e874966a86861d099273e121fed4b0954b7d/modules/options/src/main/scala/scala/build/internals/Util.scala#L57-L77

  def module(mod: _root_.dependency.Module): coursierapi.Module =
    coursierapi.Module.of(mod.organization, mod.name, javaMap(mod.attributes))

  def dependency(dep: _root_.dependency.Dependency): coursierapi.Dependency = {
    val mod = module(dep.module)
    var dep0 = coursierapi.Dependency.of(mod, dep.version)
    if (dep.exclude.nonEmpty)
      dep0 = dep0.withExclusion {
        javaSet {
          dep.exclude
            .toSet[_root_.dependency.Module]
            .map { mod =>
              new java.util.AbstractMap.SimpleEntry(
                mod.organization,
                mod.name
              ): java.util.Map.Entry[String, String]
            }
        }
      }
    val cl = dep.userParamsMap.get("classifier").flatMap(_.flatMap(_.toSeq).headOption)
      .orElse(Option(dep0.getPublication).map(_.getClassifier))
      .getOrElse("")
    val tpe = dep.userParamsMap.get("type").flatMap(_.flatMap(_.toSeq).headOption)
      .orElse(Option(dep0.getPublication).map(_.getType))
      .getOrElse("")
    val ext = dep.userParamsMap.get("ext").flatMap(_.flatMap(_.toSeq).headOption)
      .orElse(Option(dep0.getPublication).map(_.getExtension))
      .getOrElse("")
    val pubName = Option(dep0.getPublication).map(_.getName)
      .getOrElse("")
    dep0 = dep0.withPublication(
      if (pubName.isEmpty && tpe.isEmpty && ext.isEmpty && cl.isEmpty)
        null
      else
        new coursierapi.Publication(pubName, tpe, ext, cl)
    )
    // "intransitive" or "intransitive=true" make the dependency intransitive, but not
    // "intransitive=false" (the first value wins, like for classifier, type, ext)
    val intransitive = dep.userParamsMap.get("intransitive")
      .flatMap(_.headOption)
      .exists(!_.contains("false"))
    if (intransitive)
      dep0 = dep0.withTransitive(false)
    dep0
  }

}
