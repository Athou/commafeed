import { MantineProvider } from "@mantine/core"
import { render } from "@testing-library/react"
import { afterEach, describe, expect, it, vi } from "vitest"
import { useAppSelector } from "@/app/store"
import { ShareButtons } from "./ShareButtons"

vi.mock(import("@/app/store"), () => ({ useAppSelector: vi.fn() }))

const gridSelector = ".mantine-SimpleGrid-root"
const columnProperty = "--sg-cols"

describe("ShareButtons", () => {
    afterEach(() => vi.unstubAllGlobals())

    it.each([
        { clipboard: true, share: false, sites: {}, columns: 1 },
        { clipboard: true, share: true, sites: { email: true }, columns: 2 },
        { clipboard: false, share: false, sites: { email: true, gmail: true }, columns: 2 },
        { clipboard: true, share: false, sites: { email: true, gmail: true, twitter: true }, columns: 3 },
        {
            clipboard: false,
            share: false,
            sites: { email: true, gmail: true, twitter: true, buffer: true, tumblr: true },
            columns: 4,
        },
    ])(
        "uses $columns columns for $sites with clipboard=$clipboard and share=$share",
        ({ clipboard, share, sites, columns }) => {
            vi.stubGlobal("navigator", { clipboard: clipboard ? {} : undefined, share: share ? vi.fn() : undefined })
            vi.mocked(useAppSelector).mockReturnValue(sites)

            const { container } = render(<ShareButtons url="https://example.org" description="Story" />, {
                wrapper: MantineProvider,
            })

            const grids = container.querySelectorAll(gridSelector)
            expect(grids).toHaveLength(Number(clipboard || share) + Number(Object.keys(sites).length > 0))
            for (const grid of grids) {
                expect(getComputedStyle(grid).getPropertyValue(columnProperty)).toBe(String(columns))
            }
        }
    )
})
