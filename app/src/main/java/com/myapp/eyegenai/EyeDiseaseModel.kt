package com.myapp.eyegenai

import android.content.Context
import android.graphics.Bitmap
import org.tensorflow.lite.Interpreter
import org.tensorflow.lite.support.image.TensorImage
import org.tensorflow.lite.support.image.ImageProcessor
import org.tensorflow.lite.support.image.ops.ResizeOp
import org.tensorflow.lite.support.tensorbuffer.TensorBuffer
import org.tensorflow.lite.DataType
import java.io.FileInputStream
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel

object EyeDiseaseModel {

    // ------------------------------
    // LOAD MODEL FROM ASSETS (.tflite)
    // ------------------------------
    private fun loadModelFile(context: Context, filename: String): MappedByteBuffer {
        val assetFileDescriptor = context.assets.openFd(filename)
        val inputStream = FileInputStream(assetFileDescriptor.fileDescriptor)
        val fileChannel = inputStream.channel
        return fileChannel.map(
            FileChannel.MapMode.READ_ONLY,
            assetFileDescriptor.startOffset,
            assetFileDescriptor.declaredLength
        )
    }

    // ------------------------------
    // RUN MODEL & RETURN PREDICTIONS
    // ------------------------------
    fun runModel(context: Context, bitmap: Bitmap, modelName: String): FloatArray {

        val tfliteModel = loadModelFile(context, modelName)
        val interpreter = Interpreter(tfliteModel)

        // 1️⃣ Pre-process image → resize to 224 ✓
        val imageProcessor = ImageProcessor.Builder()
            .add(ResizeOp(224, 224, ResizeOp.ResizeMethod.BILINEAR))
            .build()

        val tensorImage = TensorImage(DataType.FLOAT32)
        tensorImage.load(bitmap)
        val processedImage = imageProcessor.process(tensorImage)

        // 2️⃣ Prepare output buffer → Example: ImageNet = 1000 classes
        val outputBuffer = TensorBuffer.createFixedSize(intArrayOf(1, 1000), DataType.FLOAT32)

        // 3️⃣ Run model
        interpreter.run(processedImage.buffer, outputBuffer.buffer)

        interpreter.close()
        return outputBuffer.floatArray
    }

    // ------------------------------
    // LOAD LABELS.TXT FROM ASSETS
    // ------------------------------
    fun loadLabels(context: Context): List<String> {
        return context.assets.open("labels.txt")
            .bufferedReader()
            .readLines()
    }

    // ------------------------------
    // GET TOP PREDICTION
    // ------------------------------
    fun getTopPrediction(scores: FloatArray, labels: List<String>): String {
        val maxIndex = scores.indices.maxByOrNull { scores[it] } ?: -1
        return if (maxIndex >= 0 && maxIndex < labels.size)
            labels[maxIndex]
        else
            "Unknown"
    }
}
