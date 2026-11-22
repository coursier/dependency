package dependency
package parser

object DependencyParser {

  // Accepts the same syntax as ModuleParser.parse (so that rendered exclusions parse back), with
  // '%' rather than ':' as separator
  private def parseExclude(input: String): Either[String, AnyModule] =
    ModuleParser.parse(input, "%").left.map { err =>
      s"Unrecognized excluded module: '$input' (expected: org%name or org%%name): $err"
    }

  private def parseParam(input: String): (String, Option[String]) =
    input.split("=", 2) match {
      // the match is total
      case Array(k)    => (k, None)
      case Array(k, v) => (k, Some(v))
    }

  def parse(input: String): Either[String, AnyDependency] =
    parse(input, acceptInlineConfiguration = true)

  def parse(input: String, acceptInlineConfiguration: Boolean): Either[String, AnyDependency] =
    ModuleParser.parsePrefix(input).flatMap {
      case (module, remaining) =>
        val (version, configOpt, params) = splitRemainingPart(remaining, acceptInlineConfiguration)
        assert(acceptInlineConfiguration || configOpt.isEmpty)
        val version0 =
          if (acceptInlineConfiguration && version == " ") ""
          else version

        val (excludeParams, remainingParams) = params.partition(_.startsWith("exclude="))
        val maybeExclusions                  = excludeParams
          .iterator
          .map(_.stripPrefix("exclude="))
          .foldLeft[Either[String, CovariantSet[AnyModule]]](Right(CovariantSet())) {
            (eitherAcc, input) =>
              for {
                acc <- eitherAcc
                elem <- parseExclude(input)
              } yield acc += elem
          }

        for {
          _ <- ModuleParser.validateValue(version0, "version")
          exclusions <- maybeExclusions
        } yield {
          val userParams = remainingParams.iterator.map(parseParam).toSeq ++
            configOpt.toSeq.map(DependencyLike.inlineConfigurationParam -> Some(_))
          DependencyLike(module, version0, exclusions, userParams)
        }
    }

  private def splitRemainingPart(
    input: String,
    acceptInlineConfiguration: Boolean
  ): (String, Option[String], Seq[String]) = {

    // empty parameters, like in "org:name:1.0," or "org:name:1.0,,a=b", are ignored
    def simpleSplit(s: String): (String, Seq[String]) = {
      // with a negative limit, split always returns at least one element
      val split = s.split(ModuleParser.paramSeparator, -1)
      (split.head, split.tail.filter(_.nonEmpty).toSeq)
    }

    // Version intervals, like "[1.0,2.0)", contain commas, so we look for their end before
    // splitting params. Unions of intervals, like "(,1.0],[1.2,)", are accepted too.
    def intervalEnd(from: Int): Option[Int] = {
      val idx = input.indexWhere(c => c == ']' || c == ')', from)
      if (idx < 0) None
      else {
        val end                = idx + 1
        val followedByInterval = input.startsWith(",[", end) || input.startsWith(",(", end)
        if (followedByInterval) intervalEnd(end + 2).orElse(Some(end))
        else Some(end)
      }
    }

    val splitAtOpt =
      if (input.startsWith("[") || input.startsWith("(")) intervalEnd(1)
      else None

    val (versionPart, attrs0) = splitAtOpt match {
      case None      => simpleSplit(input)
      case Some(idx) =>
        val (ver, attrsPart)   = input.splitAt(idx)
        val (coordsEnd, attrs) = simpleSplit(attrsPart)
        (ver + coordsEnd, attrs)
    }

    if (acceptInlineConfiguration)
      versionPart.split(ModuleParser.argSeparator, 2) match {
        case Array(ver, config) => (ver, Some(config), attrs0)
        case Array(ver)         => (ver, None, attrs0)
      }
    else
      (versionPart, None, attrs0)
  }

}
