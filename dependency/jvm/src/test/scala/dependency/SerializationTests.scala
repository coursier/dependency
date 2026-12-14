package dependency

import com.eed3si9n.expecty.Expecty.expect

import java.io.{ByteArrayInputStream, ByteArrayOutputStream, ObjectInputStream, ObjectOutputStream}

class SerializationTests extends munit.FunSuite {

  private def roundTrip[T](value: T): T = {
    val baos = new ByteArrayOutputStream
    val oos  = new ObjectOutputStream(baos)
    oos.writeObject(value)
    oos.close()
    val ois = new ObjectInputStream(new ByteArrayInputStream(baos.toByteArray))
    try ois.readObject().asInstanceOf[T]
    finally ois.close()
  }

  test("dependency") {
    val dep = Dependency("org", "name", "1.0").copy(
      exclude = CovariantSet(Module("fu", "ba")),
      userParams = Seq("intransitive" -> None)
    )
    expect(roundTrip(dep) == dep)
  }
}
