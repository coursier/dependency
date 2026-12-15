package dependency.literal

/** Runtime checks of values interpolated in `mod"…"` and `dep"…"`, called by the code these
  * interpolators generate. Not meant to be called directly.
  */
object LiteralChecks {
  def nonNull(value: String, code: String): String =
    if (value == null)
      throw new IllegalArgumentException(s"Value interpolated with $${$code} is null")
    else
      value
}
