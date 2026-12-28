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
 * [androidx.media3.effect.GlShaderProgram] que aplica os kernels clássicos de
 * upscaling (bicúbico Catmull-Rom, Lanczos-3 e Spline36) usando
 * [FRAGMENT_SHADER_PATH].
 *
 * O frame é desenhado numa textura de saída ampliada; o shader reamostra a
 * entrada com o kernel escolhido em [modeIdentificador]. Sempre amplia até o
 * alvo ([targetWidth] x [targetHeight]) quando ele é maior que a fonte — se a
 * fonte já for maior, o frame passa inalterado.
 *
 * @param modeIdentificador índice do kernel no shader (2 = bicúbico,
 *   5 = Lanczos-3, 7 = Spline36).
 */
@UnstableApi
class UpscaleShaderProgram(
    context: Context,
    private val targetWidth: Int,
    private val targetHeight: Int,
    private val modeIdentificador: Float
) : BaseGlShaderProgram(/* useHighPrecisionColorComponents= */ false, /* texturePoolCapacity= */ 1) {

    companion object {
        private const val VERTEX_SHADER_PATH = "shaders/vertex_shader_transformation_es2.glsl"
        private const val FRAGMENT_SHADER_PATH = "shaders/fragment_shader_upscale_es2.glsl"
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
            // uScale = inputWidth / outputWidth: < 1 ao ampliar. Usado só pelo
            // modo nearest, corrigido para amostrar em coordenadas de textura.
            glProgram.setFloatUniform(
                "uScale",
                inputWidth.toFloat() / outputWidth.toFloat().coerceAtLeast(1f)
            )
            glProgram.setFloatUniform("uCasStrength", 0f)
            glProgram.setFloatUniform("uSplitCompare", 0f)
            glProgram.setFloatUniform("uMode", modeIdentificador)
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
