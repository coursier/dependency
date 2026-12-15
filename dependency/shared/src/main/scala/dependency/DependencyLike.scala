package dependency

final case class DependencyLike[+A <: NameAttributes, +E <: NameAttributes](
  module: ModuleLike[A],
  version: String,
  exclude: CovariantSet[ModuleLike[E]],
  userParams: Seq[(String, Option[String])]
) {

  ModuleLike.validateValue(version, "version")

  def applyParams(params: ScalaParameters): Dependency =
    DependencyLike(
      module.applyParams(params),
      version,
      exclude.map(_.applyParams(params)),
      userParams
    )

  def organization: String = module.organization
  def name: String = module.name
  def nameAttributes: A = module.nameAttributes
  def attributes: Map[String, String] = module.attributes

  lazy val userParamsMap: Map[String, Seq[Option[String]]] = userParams
    .groupBy(_._1)
    .map { case (k, v) => k -> v.map(_._2) }

  // rendered as a ":config" suffix, rather than as a parameter, when it can be parsed back that way
  private lazy val inlineConfiguration: Option[String] =
    userParams.filter(_._1 == DependencyLike.inlineConfigurationParam) match {
      case Seq((_, Some(config))) if config.nonEmpty && !config.contains(",") => Some(config)
      case _                                                                  => None
    }

  private def excludeString: String =
    exclude.toVector.map(",exclude=" + _.render("%")).sorted.mkString
  private def userParamsString: String =
    userParams
      .filter(_._1 != DependencyLike.inlineConfigurationParam || inlineConfiguration.isEmpty)
      .map {
        case (k, None)    => k
        case (k, Some(v)) => s"$k=$v"
      }
      .sorted
      .map("," + _)
      .mkString
  private def paramsString: String =
    excludeString ++ userParamsString
  def render: String = {
    val b = new StringBuilder
    b ++= module.render
    if (version.nonEmpty || inlineConfiguration.nonEmpty) {
      b += ':'
      // the parser reads a " " version followed by a configuration as an empty version
      b ++= (if (version.isEmpty) " " else version)
    }
    for (config <- inlineConfiguration) {
      b += ':'
      b ++= config
    }
    b ++= paramsString
    b.result()
  }
  override def toString: String =
    render
}

object DependencyLike {

  /** Key of the user parameter holding the configuration of "org:name:version:config" strings */
  def inlineConfigurationParam: String = "$inlineConfiguration"
  def apply[A <: NameAttributes, E <: NameAttributes](
    module: ModuleLike[A],
    version: String,
    exclude: CovariantSet[ModuleLike[E]]
  ): DependencyLike[A, E] =
    DependencyLike[A, E](
      module,
      version,
      exclude,
      Nil
    )

  def apply[A <: NameAttributes](
    module: ModuleLike[A],
    version: String
  ): DependencyLike[A, NameAttributes] =
    DependencyLike[A, NameAttributes](
      module,
      version,
      CovariantSet.empty[AnyModule],
      Nil
    )
}
