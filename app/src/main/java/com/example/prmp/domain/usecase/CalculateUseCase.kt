package com.example.prmp.domain.usecase

import com.example.prmp.domain.model.Operation
import java.lang.ArithmeticException

class CalculateUseCase {
    fun execute(firstNumber: Double, secondNumber: Double, operation: Operation): Double {
        return when (operation) {
            Operation.ADD -> firstNumber + secondNumber
            Operation.SUBTRACT -> firstNumber - secondNumber
            Operation.MULTIPLY -> firstNumber * secondNumber
            Operation.DIVIDE -> {
                if (secondNumber == 0.0) {
                    throw ArithmeticException("Деление на ноль!")
                }
                firstNumber / secondNumber
            }
        }
    }
}