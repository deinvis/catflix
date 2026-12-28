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
 * [androidx.media3.effect.GlShaderProgram] que aplica FSR 1.0 (EASU + RCAS) num
 * único passe, usando [FRAGMENT_SHADER_PATH].
 */
@UnstableApi
class FsrShaderProgram(
    context: Context,
    private val targetWidth: Int,
    private val targetHeight: Int
) : BaseGlShaderProgram(/* useHighPrecisionColorComponents= */ false, /* texturePoolCapacity= */ 1) {

    companion object {
        private const val VERTEX_SHADER_PATH = "shaders/vertex_shader_transformation_es2.glsl"
        private const val FRAGMENT_SHADER_PATH = "shaders/fragment_shader_fsr_es2.glsl"
    }

    private val glProgram: GlProgram

    private var inputWidth = 0
    private var inputHeight = 0
    private var outputWidth = 0
    private var outputHeight = 0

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
        outputWidth = (inputWidth * scale).toInt().coerceAtLeast(1)
        outputHeight = (inputHeight * scale).toInt().coerceAtLeast(1)
        return Size(outputWidth, outputHeight)
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        // Sem frame válido (carregando/transição) não executa o shader.
        if (inputWidth <= 0 || inputHeight <= 0) return
        try {
            glProgram.use()
            glProgram.setSamplerTexIdUniform("uTexSampler", inputTexId, /* texUnitIndex= */ 0)
            glProgram.setFloatsUniform(
                "uInputSize",
                floatArrayOf(inputWidth.toFloat(), inputHeight.toFloat())
            )
            glProgram.setFloatUniform(
                "uEasuCon0X",
                inputWidth.toFloat() / outputWidth.toFloat().coerceAtLeast(1f)
            )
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
