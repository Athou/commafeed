import { describe, expect, it } from "vitest"
import { publicationDateRequest } from "@/app/entries/publication-dates"

describe("publication date boundaries", () => {
    it("leaves both bounds optional", () => {
        expect(publicationDateRequest()).toEqual({ publishedFrom: undefined, publishedBefore: undefined })
    })

    it("includes a single selected day using local midnight and the following midnight", () => {
        expect(publicationDateRequest({ from: "2026-03-08", to: "2026-03-08" })).toEqual({
            publishedFrom: new Date(2026, 2, 8).getTime(),
            publishedBefore: new Date(2026, 2, 9).getTime(),
        })
    })

    it("handles an open-ended start", () => {
        expect(publicationDateRequest({ from: "2026-03-01", to: "" })).toEqual({
            publishedFrom: new Date(2026, 2, 1).getTime(),
            publishedBefore: undefined,
        })
    })

    it("handles an open-ended end and a year boundary", () => {
        expect(publicationDateRequest({ from: "", to: "2026-12-31" })).toEqual({
            publishedFrom: undefined,
            publishedBefore: new Date(2027, 0, 1).getTime(),
        })
    })
})
