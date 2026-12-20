package dev.verrou.data

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import dev.verrou.security.KeystoreKeys
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

public class StateStore(context: Context, keys: KeystoreKeys) {

	private val scope: CoroutineScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

	private val store: DataStore<VerrouState> = DataStoreFactory.create(
		serializer = EncryptedSerializer(keys),
		corruptionHandler = ReplaceFileCorruptionHandler { VerrouState() },
		scope = this.scope,
		produceFile = { File(context.noBackupFilesDir, "verrou.state") },
	)

	public val current: StateFlow<VerrouState?> = this.store.data.stateIn(this.scope, SharingStarted.Eagerly, null)

	public fun now(): VerrouState = this.current.value ?: runBlocking { this@StateStore.store.data.first() }

	public suspend fun update(transform: (VerrouState) -> VerrouState): VerrouState = try {
		this.store.updateData { transform(it) }
	} catch (_: IOException) {
		this.now()
	}

	public fun launchUpdate(transform: (VerrouState) -> VerrouState) {
		this.scope.launch { this@StateStore.update(transform) }
	}

	private class EncryptedSerializer(private val keys: KeystoreKeys) : Serializer<VerrouState> {

		private val json: Json = Json {
			this.ignoreUnknownKeys = true
		}

		override val defaultValue: VerrouState = VerrouState()

		override suspend fun readFrom(input: InputStream): VerrouState {
			val bytes = input.readBytes()
			if (bytes.size < 13) {
				return this.defaultValue
			}
			try {
				val cipher = Cipher.getInstance("AES/GCM/NoPadding")
				cipher.init(Cipher.DECRYPT_MODE, this.keys.stateKey(), GCMParameterSpec(128, bytes, 0, 12))
				val plain = cipher.doFinal(bytes, 12, bytes.size - 12)
				return this.json.decodeFromString(VerrouState.serializer(), plain.decodeToString())
			} catch (exception: AEADBadTagException) {
				throw CorruptionException("Unreadable state", exception)
			} catch (exception: SerializationException) {
				throw CorruptionException("Unreadable state", exception)
			}
		}

		override suspend fun writeTo(t: VerrouState, output: OutputStream) {
			val cipher = Cipher.getInstance("AES/GCM/NoPadding")
			cipher.init(Cipher.ENCRYPT_MODE, this.keys.stateKey())
			output.write(cipher.iv)
			output.write(cipher.doFinal(this.json.encodeToString(VerrouState.serializer(), t).encodeToByteArray()))
		}
	}
}