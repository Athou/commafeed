import { cleanup, fireEvent, renderHook } from "@testing-library/react/pure"
import { afterEach, describe, expect, it, vi } from "vitest"
import { useMousetrap } from "./useMousetrap"

function press(key: string, code: string, init: KeyboardEventInit = {}, target: HTMLElement = document.body) {
    fireEvent.keyPress(target, { key, code, which: key.charCodeAt(0), ...init })
}

describe("useMousetrap", () => {
    afterEach(cleanup)

    it("handles non-Latin letters by physical key only while mounted", () => {
        const next = vi.fn()
        const { unmount } = renderHook(() => useMousetrap("j", next))
        press("о", "KeyJ")
        expect(next).toHaveBeenCalledTimes(1)
        unmount()
        press("о", "KeyJ")
        expect(next).toHaveBeenCalledTimes(1)
    })

    it("keeps Latin shortcuts character based", () => {
        const next = vi.fn()
        renderHook(() => useMousetrap("j", next))
        press("j", "KeyH")
        press("h", "KeyJ")
        expect(next).toHaveBeenCalledTimes(1)
    })

    it("supports non-Latin sequences", () => {
        const home = vi.fn()
        renderHook(() => useMousetrap("g a", home))
        press("п", "KeyG")
        press("ф", "KeyA")
        expect(home).toHaveBeenCalledTimes(1)
    })

    it("leaves editable fields, composition and modified letters alone", () => {
        const next = vi.fn()
        renderHook(() => useMousetrap("j", next))
        const input = document.createElement("input")
        document.body.append(input)
        press("о", "KeyJ", {}, input)
        input.remove()
        press("о", "KeyJ", { isComposing: true })
        press("о", "KeyJ", { altKey: true })
        press("о", "KeyJ", { ctrlKey: true })
        press("о", "KeyJ", { metaKey: true })
        press("О", "KeyJ", { shiftKey: true })
        expect(next).not.toHaveBeenCalled()
    })

    it("handles a shifted letter once on keydown", () => {
        const shifted = vi.fn()
        const next = vi.fn()
        renderHook(() => useMousetrap("shift+j", shifted))
        renderHook(() => useMousetrap("j", next))
        fireEvent.keyDown(document.body, { key: "О", code: "KeyJ", which: 74, shiftKey: true })
        press("О", "KeyJ", { shiftKey: true })
        expect(shifted).toHaveBeenCalledTimes(1)
        expect(next).not.toHaveBeenCalled()
    })
})
