import { MantineProvider } from "@mantine/core"
import { render, screen } from "@testing-library/react"
import { describe, expect, it } from "vitest"
import { Logo } from "./Logo"

describe("Logo", () => {
    it.each([
        { primaryColor: "orange", themed: true, fill: "#f88a14" },
        { primaryColor: "lime", themed: true, fill: "var(--mantine-primary-color-filled)" },
        { primaryColor: "lime", themed: false, fill: "#f88a14" },
    ])("uses $fill for $primaryColor with themed=$themed", ({ primaryColor, themed, fill }) => {
        render(
            <MantineProvider theme={{ primaryColor }}>
                <Logo size={24} themed={themed} />
            </MantineProvider>
        )
        const logo = screen.getByRole("img", { name: "CommaFeed logo" })
        expect(logo.querySelector("rect")).toHaveAttribute("fill", fill)
    })
})
