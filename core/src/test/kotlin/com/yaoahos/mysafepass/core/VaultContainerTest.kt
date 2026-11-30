package com.yaoahos.mysafepass.core

import com.yaoahos.mysafepass.core.crypto.VaultContainer
import com.yaoahos.mysafepass.core.crypto.VaultFormatException
import com.yaoahos.mysafepass.core.crypto.Crypto
import com.yaoahos.mysafepass.core.crypto.WrongPasswordException
import com.yaoahos.mysafepass.core.json.AppJson
import com.yaoahos.mysafepass.core.model.Field
import com.yaoahos.mysafepass.core.model.FieldType
import com.yaoahos.mysafepass.core.model.Vault
import com.yaoahos.mysafepass.core.model.VaultItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files
import javax.crypto.spec.SecretKeySpec

class VaultContainerTest {
    @Test
    fun `empty payload round trip`() {
        val key = SecretKeySpec(Crypto.randomBytes(32), "AES")
        val encrypted = Crypto.encrypt(key, ByteArray(0), ByteArray(0))
        assertTrue(Crypto.decrypt(key, encrypted, ByteArray(0)).isEmpty())
    }
    @Test
    fun `round trip encrypts and decrypts`() {
        val vault = Vault(name = "测试库")
        vault.items.add(
            VaultItem(
                title = "示例",
                fields = mutableListOf(Field(label = "密码", value = "s3cret", type = FieldType.PASSWORD))
            )
        )
        val password = "correct horse battery staple".toCharArray()
        val container = VaultContainer.create(vault, password)
        val bytes = container.toBytes()

        val reopened = VaultContainer.open(bytes, password)
        assertEquals("测试库", reopened.vault.name)
        assertEquals("s3cret", reopened.vault.items.first().primaryPassword)
        assertTrue(reopened.vault.contentKey.isNotBlank())
    }

    @Test(expected = WrongPasswordException::class)
    fun `wrong password fails`() {
        val container = VaultContainer.create(Vault(), "password-123".toCharArray())
        VaultContainer.open(container.toBytes(), "password-456".toCharArray())
    }

    @Test
    fun `change password keeps content key and items`() {
        val vault = Vault(name = "库")
        val container = VaultContainer.create(vault, "old-password".toCharArray())
        val contentKey = container.contentKey.encoded.copyOf()
        val changed = container.changePassword("new-password".toCharArray())
        val reopened = VaultContainer.open(changed.toBytes(), "new-password".toCharArray())
        assertEquals("库", reopened.vault.name)
        assertTrue(contentKey.contentEquals(reopened.contentKey.encoded))
        assertNotEquals("old-password", "new-password")
    }

    @Test
    fun `file save and open`() {
        val dir = Files.createTempDirectory("spv-test")
        val file = dir.resolve("vault.spv")
        val container = VaultContainer.create(Vault(name = "文件库"), "password-123".toCharArray())
        container.saveTo(file)
        val reopened = VaultContainer.open(file, "password-123".toCharArray())
        assertEquals("文件库", reopened.vault.name)
    }

    // ---------------------------------------------------------------- 容器 v1

    private fun intAt(bytes: ByteArray, offset: Int): Int =
        ((bytes[offset].toInt() and 0xFF) shl 24) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 8) or
            (bytes[offset + 3].toInt() and 0xFF)

    private fun resource(name: String): ByteArray =
        requireNotNull(javaClass.getResourceAsStream("/interop/$name")) { "缺少测试资源 $name" }
            .use { it.readBytes() }

    @Test
    fun `writes version 1 with fixed argon2id header`() {
        val vault = Vault(name = "测试库")
        vault.items.add(VaultItem(title = "示例", fields = mutableListOf(Field(label = "密码", value = "s3cret", type = FieldType.PASSWORD))))
        val password = "correct horse battery staple".toCharArray()
        val bytes = VaultContainer.create(vault, password).toBytes()

        assertEquals("SPV1", bytes.copyOfRange(0, 4).toString(Charsets.US_ASCII))
        assertEquals("新写出的容器版本为 1", 1, intAt(bytes, 4))
        assertEquals("KDF 固定 Argon2id", 2, intAt(bytes, 8))
        assertEquals(Crypto.ARGON2_M_COST_KIB, intAt(bytes, 12))
        assertEquals(Crypto.ARGON2_T_COST, intAt(bytes, 16))
        assertEquals(Crypto.ARGON2_P_COST, intAt(bytes, 20))
        assertEquals("salt 长度", 16, intAt(bytes, 24))

        val reopened = VaultContainer.open(bytes, password)
        assertEquals(1, reopened.version())
        assertEquals("测试库", reopened.vault.name)
        assertEquals("s3cret", reopened.vault.items.first().primaryPassword)
    }

    @Test
    fun `argon2id with fixed params is deterministic`() {
        val salt = ByteArray(16) { it.toByte() }
        val password = "MySafePass-Test".toCharArray()
        val first = Crypto.deriveKeyArgon2id(
            password,
            salt,
            Crypto.ARGON2_M_COST_KIB,
            Crypto.ARGON2_T_COST,
            Crypto.ARGON2_P_COST
        )
        assertEquals(
            "08A58108D6C59292ABEEF3B2B6EB5E04144DBC19E54311B618B057AF423809B3",
            Crypto.toHex(first.encoded)
        )
        val second = Crypto.deriveKeyArgon2id(password, salt)
        assertTrue("固定参数下同一口令必须派生同一密钥", first.encoded.contentEquals(second.encoded))
    }

    @Test
    fun `gzip actually shrinks the payload`() {
        val vault = Vault(name = "压缩测试")
        repeat(300) { index ->
            vault.items.add(
                VaultItem(
                    title = "站点 $index",
                    fields = mutableListOf(
                        Field(label = "账号", value = "user$index@example.com"),
                        Field(label = "密码", value = "Pw-$index-9f3a2b7c", type = FieldType.PASSWORD),
                        Field(label = "网址", value = "https://example.com/$index")
                    )
                )
            )
        }
        val json = com.yaoahos.mysafepass.core.json.AppJson.instance
            .encodeToString(Vault.serializer(), vault)
            .toByteArray(Charsets.UTF_8)
        val packed = VaultContainer.create(vault, "password-123".toCharArray()).toBytes()
        assertTrue("压缩后应至少小一半：json=${json.size} container=${packed.size}", packed.size * 2 < json.size)
    }

    @Test
    fun `rejects non canonical lengths`() {
        val password = "password-123".toCharArray()
        val bytes = VaultContainer.create(Vault(name = "库"), password).toBytes()

        val badSalt = bytes.copyOf()
        badSalt[24] = 0
        badSalt[25] = 0
        badSalt[26] = 0
        badSalt[27] = 8
        assertTrue(runCatching { VaultContainer.open(badSalt, password) }.exceptionOrNull() is VaultFormatException)

        val badWrapped = bytes.copyOf()
        badWrapped[44] = 0
        badWrapped[45] = 0
        badWrapped[46] = 0
        badWrapped[47] = 59
        assertTrue(runCatching { VaultContainer.open(badWrapped, password) }.exceptionOrNull() is VaultFormatException)

        val badPayload = bytes.copyOf()
        val payloadLenOff = 48 + 60
        badPayload[payloadLenOff] = 0
        badPayload[payloadLenOff + 1] = 0
        badPayload[payloadLenOff + 2] = 0
        badPayload[payloadLenOff + 3] = 27
        assertTrue(runCatching { VaultContainer.open(badPayload, password) }.exceptionOrNull() is VaultFormatException)
    }

    @Test
    fun `reads fixture produced by desktop`() {
        val password = resource("known2.password.txt").toString(Charsets.UTF_8).trim().toCharArray()
        val opened = VaultContainer.open(resource("known2.spv"), password)
        val expected = AppJson.instance.decodeFromString(
            Vault.serializer(),
            resource("known2.vault.json").toString(Charsets.UTF_8)
        )
        assertEquals(expected, opened.vault)
    }

    @Test
    fun `reads rich fixture produced by desktop`() {
        val password = resource("known1.password.txt").toString(Charsets.UTF_8).trim().toCharArray()
        val opened = VaultContainer.open(resource("known1.spv"), password)
        val expected = AppJson.instance.decodeFromString(
            Vault.serializer(),
            resource("known1.vault.json").toString(Charsets.UTF_8)
        )
        assertEquals(expected.name, opened.vault.name)
        assertEquals(expected.items.size, opened.vault.items.size)
        assertEquals(expected.labels.size, opened.vault.labels.size)
        assertEquals(expected.contentKey, opened.vault.contentKey)
    }

    @Test
    fun `rejects unknown container version`() {
        val bytes = VaultContainer.create(Vault(name = "库"), "password-123".toCharArray()).toBytes()
        bytes[7] = 99
        val failure = runCatching { VaultContainer.open(bytes, "password-123".toCharArray()) }.exceptionOrNull()
        assertTrue(failure is VaultFormatException)
        assertTrue(failure!!.message!!.contains("不支持的数据库版本：99"))
    }

    @Test
    fun `rejects tampered magic and kdf parameters`() {
        val password = "password-123".toCharArray()
        val badMagic = VaultContainer.create(Vault(name = "库"), password).toBytes()
        badMagic[3] = 'X'.code.toByte()
        val magicFailure = runCatching { VaultContainer.open(badMagic, password) }.exceptionOrNull()
        assertTrue(magicFailure is VaultFormatException)
        assertTrue(magicFailure!!.message!!.contains("不是有效的保险库文件"))

        val badParams = VaultContainer.create(Vault(name = "库"), password).toBytes()
        badParams[15] = 1 // 把 m 从 65536 改成 65537
        val paramFailure = runCatching { VaultContainer.open(badParams, password) }.exceptionOrNull()
        assertTrue(paramFailure is VaultFormatException)
        assertTrue(paramFailure!!.message!!.contains("Argon2 内存参数与当前格式不一致"))
    }
}
