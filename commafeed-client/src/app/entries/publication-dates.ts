export interface PublicationDates {
    from: string
    to: string
}

/** Use local calendar boundaries, including the whole last day even across DST changes. */
export function publicationDateRequest(dates?: PublicationDates) {
    const midnight = (date: string, nextDay: boolean) => {
        const [year, month, day] = date.split("-").map(Number)
        return new Date(year, month - 1, day + (nextDay ? 1 : 0)).getTime()
    }
    return {
        publishedFrom: dates?.from ? midnight(dates.from, false) : undefined,
        publishedBefore: dates?.to ? midnight(dates.to, true) : undefined,
    }
}
