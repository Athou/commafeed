import Mousetrap, { type ExtendedKeyboardEvent } from "mousetrap"
import { useEffect, useRef } from "react"

const letterCode = /^Key([A-Z])$/
const nonLatinLetter = /^(?!\p{Script=Latin})\p{Letter}$/u
const mousetrap = new Mousetrap()
const handleKey = mousetrap.handleKey.bind(mousetrap)

mousetrap.handleKey = (character, modifiers, event) => {
    if (event.isComposing) return

    const physicalLetter =
        modifiers.length === 0 && nonLatinLetter.test(event.key) ? letterCode.exec(event.code)?.[1] : undefined
    handleKey(physicalLetter?.toLowerCase() ?? character, modifiers, event)
}

type Callback = (e: ExtendedKeyboardEvent, combo: string) => void

export const useMousetrap = (key: string | string[], callback: Callback) => {
    // use a ref to avoid unbinding/rebinding every time the callback changes
    const callbackRef = useRef(callback)
    callbackRef.current = callback

    useEffect(() => {
        mousetrap.bind(key, (event, combo) => {
            callbackRef.current(event, combo)

            // prevent default behavior
            return false
        })
        return () => {
            mousetrap.unbind(key)
        }
    }, [key])
}
