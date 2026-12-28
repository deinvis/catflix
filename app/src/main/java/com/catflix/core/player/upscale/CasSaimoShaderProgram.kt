package com.catflix.core.player.upscale

import android.content.Context
import android.opengl.GLES20
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BaseGlShaderProgram
import java.io.IOException

/**
 * [androidx.media3.effect.GlShaderProgram] que aplica o upscaling CAS estilo
 * SaimoTV: nitidez adaptativa de contraste sobre luminância Rec.709, com noise
 * gate (não amplifica blocos de compressão) e trava anti-halo.
 *
 * @param intensidade força da nitidez (0..1). Saimo usa ~0.55 (HD) e ~0.82 (4K).
 * @param ultra4k modo 4K: força maior e contribuição das diagonais.
 */
@UnstableApi
class CasSaimoShaderProgram(
    context: Context,
    private val targetWidth: Int,
    private val targetHeight: Int,
    private val intensidade: Float,
    private val ultra4k: Boolean
) : BaseGlShaderProgram(/* useHighPrecisionColorComponents= */ false, /* texturePoolCapacity= */ 1) {

    companion object {
        private const val VERTEX_SHADER_PATH = "shaders/vertex_shader_transformation_es2.glsl"
        private const val FRAGMENT_SHADER_PATH = "shaders/fragment_shader_cas_saimo_es2.glsl"
    }

    private val glProgram: GlProgram

    private var inputWidth = 0
    private var inputHeight = 0

    init {
        try {
            glProgram = GlProgram(context, VERTEX_SHADER_PATH, FRAGMENT_SHADER_PATH)
        } catch (e: IOException) {
            throw VideoFrameProcessingException(e)
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e)
        }

        glProgram.setBufferAttribute(
            "aFramePosition",
            GlUtil.getNormalizedCoordinateBounds(),
            GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE
        )

        val identityMatrix = GlUtil.create4x4IdentityMatrix()
        glProgram.setFloatsUniform("uTransformationMatrix", identityMatrix)
        glProgram.setFloatsUniform("uTexTransformationMatrix", identityMatrix)
    }

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        this.inputWidth = inputWidth
        this.inputHeight = inputHeight
        val scale = computeUpscaleScale(targetWidth, targetHeight, inputWidth, inputHeight)
        return Size(
            (inputWidth * scale).toInt().coerceAtLeast(1),
            (inputHeight * scale).toInt().coerceAtLeast(1)
        )
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        // Sem frame válido (carregando/transição) não executa o shader.
        if (inputWidth <= 0 || inputHeight <= 0) return
        try {
            glProgram.use()
            glProgram.setSamplerTexIdUniform("uTexSampler", inputTexId, /* texUnitIndex= */ 0)
            // uTexelSize = (1/w, 1/h) da entrada, como o shader do Saimo espera.
            glProgram.setFloatsUniform(
                "uTexelSize",
                floatArrayOf(1f / inputWidth.toFloat(), 1f / inputHeight.toFloat())
            )
            glProgram.setFloatUniform("uSharpness", intensidade)
            glProgram.setFloatUniform("uUltraMode", if (ultra4k) 1f else 0f)
            glProgram.setFloatUniform("uSplitCompare", 0f)
            glProgram.bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, /* first= */ 0, /* count= */ 4)
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e, presentationTimeUs)
        }
    }

    override fun release() {
        super.release()
        try {
            glProgram.delete()
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e)
        }
    }
}
