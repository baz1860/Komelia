// British English layer over dictionaryapi.dev.
// The API has no British option (en_GB is treated as en) and its Wiktionary-sourced
// definitions use American spelling, so this module:
//  - retries a British spelling that isn't found with its American spelling
//  - picks the UK pronunciation when the entry has one
//  - converts American spellings in definitions and examples to British
// An identical copy lives in komga-webui and ttu-ebook-reader; keep them in step.

export type BritishDefinition = {
  definition?: string
  example?: string
}

export type BritishMeaning = {
  partOfSpeech?: string
  definitions?: BritishDefinition[]
}

export type BritishEntry = {
  word?: string
  phonetic?: string
  meanings?: BritishMeaning[]
}

type RawPhonetic = {
  text?: string
  audio?: string
}

type RawEntry = BritishEntry & {
  phonetics?: RawPhonetic[]
}

export type BritishLookupResult =
  | {found: true, entries: BritishEntry[], phonetic?: string}
  | {found: false, status: number}

const API_URL = 'https://api.dictionaryapi.dev/api/v2/entries/en/'

export async function lookupBritish(
  word: string,
  fetchFunction: typeof fetch,
  signal?: AbortSignal,
): Promise<BritishLookupResult> {
  const candidates = [...new Set([word.toLowerCase(), ...americanSpellings(word.toLowerCase())])]
  let lastStatus = 404
  for (const candidate of candidates) {
    const response = await fetchFunction.call(window, API_URL + encodeURIComponent(candidate), {
      signal,
      cache: 'no-store',
    })
    if (response.ok) {
      const raw = await response.json() as RawEntry[]
      if (Array.isArray(raw) && raw.length) {
        return {found: true, entries: raw.map(britishEntry), phonetic: britishPhonetic(raw)}
      }
    }
    lastStatus = response.status
    // only a 404 is worth retrying with another spelling
    if (response.status !== 404) break
  }
  return {found: false, status: lastStatus}
}

function britishEntry(entry: RawEntry): BritishEntry {
  return {
    word: entry.word,
    phonetic: entry.phonetic,
    meanings: (entry.meanings ?? []).map(meaning => ({
      partOfSpeech: meaning.partOfSpeech,
      definitions: (meaning.definitions ?? []).map(definition => ({
        definition: definition.definition && toBritishSpelling(definition.definition),
        example: definition.example && toBritishSpelling(definition.example),
      })),
    })),
  }
}

// Prefer the pronunciation whose audio is tagged UK. Wiktionary otherwise lists the
// Received Pronunciation transcription first, so fall back to the first transcription
// that isn't tied to US or Australian audio.
export function britishPhonetic(entries: RawEntry[]): string | undefined {
  const phonetics = entries.flatMap(entry => entry.phonetics ?? []).filter(p => p.text)
  const uk = phonetics.find(p => /-uk\.mp3$/i.test(p.audio ?? ''))
  if (uk) return uk.text

  const otherRegion = new Set(
    phonetics.filter(p => /-(us|au|ca)\.mp3$/i.test(p.audio ?? '')).map(p => p.text)
  )
  const untagged = phonetics.find(p => !otherRegion.has(p.text))
  if (untagged) return untagged.text

  const headline = entries.find(entry => entry.phonetic)?.phonetic
  return headline && !otherRegion.has(headline) ? headline : undefined
}

// ---- spelling ----

const US_TO_UK: Map<string, string> = buildUsToUk()
const UK_TO_US: Map<string, string[]> = buildUkToUs()

export function toBritishSpelling(text: string): string {
  return text.replace(/[A-Za-z]+/g, word => {
    const british = US_TO_UK.get(word.toLowerCase())
    return british ? matchCase(word, british) : word
  })
}

function americanSpellings(word: string): string[] {
  return UK_TO_US.get(word) ?? []
}

function matchCase(original: string, replacement: string): string {
  if (original === original.toUpperCase() && original.length > 1) return replacement.toUpperCase()
  if (original[0] === original[0].toUpperCase()) return replacement[0].toUpperCase() + replacement.slice(1)
  return replacement
}

function buildUsToUk(): Map<string, string> {
  const map = new Map<string, string>()
  const add = (us: string, uk: string) => map.set(us, uk)

  // -or → -our. Only these suffixes: -ous and -ary forms keep -or in British
  // (humorous, laborious, vigorous, honorary).
  const ourStems = [
    'arbor', 'ardor', 'armor', 'behavior', 'candor', 'clamor', 'color', 'demeanor', 'endeavor',
    'favor', 'fervor', 'flavor', 'harbor', 'honor', 'humor', 'labor', 'neighbor', 'odor',
    'parlor', 'rancor', 'rigor', 'rumor', 'savior', 'splendor', 'tumor', 'valor', 'vapor', 'vigor',
  ]
  const ourSuffixes = ['', 's', 'ed', 'ing', 'ful', 'fully', 'less', 'able', 'ably', 'ite', 'ites',
    'hood', 'hoods', 'er', 'ers', 'ist', 'ists']
  for (const stem of ourStems) {
    const uk = stem.slice(0, -2) + 'our'
    for (const suffix of ourSuffixes) add(stem + suffix, uk + suffix)
  }
  add('glamor', 'glamour')

  // -ize / -yze → -ise / -yse
  const izeStems = [
    'apolog', 'author', 'capital', 'categor', 'character', 'civil', 'colon', 'critic', 'emphas',
    'equal', 'final', 'fossil', 'general', 'harmon', 'hospital', 'ideal', 'immun', 'legal',
    'liberal', 'local', 'magnet', 'maxim', 'memor', 'minim', 'mobil', 'modern', 'monopol',
    'national', 'natural', 'neutral', 'normal', 'organ', 'polar', 'popular', 'priorit', 'real',
    'recogn', 'rational', 'special', 'standard', 'steril', 'stabil', 'summar', 'symbol',
    'sympath', 'synchron', 'theor', 'util', 'vapor', 'visual', 'vocal',
  ]
  const izeSuffixes: [string, string][] = [
    ['ize', 'ise'], ['izes', 'ises'], ['ized', 'ised'], ['izing', 'ising'], ['izer', 'iser'],
    ['izers', 'isers'], ['ization', 'isation'], ['izations', 'isations'],
  ]
  for (const stem of izeStems) {
    for (const [us, uk] of izeSuffixes) add(stem + us, stem + uk)
  }
  for (const stem of ['anal', 'paral', 'catal', 'dial', 'electrol', 'hydrol']) {
    for (const [us, uk] of [['yze', 'yse'], ['yzes', 'yses'], ['yzed', 'ysed'], ['yzing', 'ysing']]) {
      add(stem + us, stem + uk)
    }
  }

  // -er → -re (not "meter", which is also British for a measuring device)
  const reWords: [string, string][] = [
    ['center', 'centre'], ['theater', 'theatre'], ['fiber', 'fibre'], ['liter', 'litre'],
    ['caliber', 'calibre'], ['somber', 'sombre'], ['specter', 'spectre'], ['luster', 'lustre'],
    ['meager', 'meagre'], ['sepulcher', 'sepulchre'], ['saber', 'sabre'], ['scepter', 'sceptre'],
    ['centimeter', 'centimetre'], ['millimeter', 'millimetre'], ['kilometer', 'kilometre'],
    ['maneuver', 'manoeuvre'],
  ]
  for (const [us, uk] of reWords) {
    for (const suffix of ['', 's']) add(us + suffix, uk + suffix)
  }
  for (const [us, uk] of [['centered', 'centred'], ['centering', 'centring'], ['maneuvered', 'manoeuvred'],
    ['maneuvering', 'manoeuvring'], ['fibered', 'fibred']]) add(us, uk)

  // doubled l before a suffix
  for (const stem of ['travel', 'cancel', 'label', 'model', 'fuel', 'quarrel', 'signal', 'marvel',
    'level', 'channel', 'tunnel', 'dial', 'duel', 'equal', 'jewel', 'counsel', 'shovel', 'grovel',
    'revel', 'rival', 'total', 'yodel', 'snorkel', 'pedal', 'panel', 'libel', 'enamel', 'funnel']) {
    for (const suffix of ['ed', 'ing', 'er', 'ers']) add(stem + suffix, stem + 'l' + suffix)
  }
  add('jewelry', 'jewellery')
  add('marvelous', 'marvellous')

  // single l in British
  for (const [us, uk] of [['fulfill', 'fulfil'], ['fulfills', 'fulfils'], ['fulfillment', 'fulfilment'],
    ['enroll', 'enrol'], ['enrolls', 'enrols'], ['enrollment', 'enrolment'], ['installment', 'instalment'],
    ['skillful', 'skilful'], ['skillfully', 'skilfully'], ['willful', 'wilful'], ['willfully', 'wilfully'],
    ['distill', 'distil'], ['instill', 'instil'], ['instills', 'instils']]) add(us, uk)

  // -ense / -og / -ae- / -oe- and other single words
  const words: [string, string][] = [
    ['defense', 'defence'], ['offense', 'offence'], ['pretense', 'pretence'],
    ['defenses', 'defences'], ['offenses', 'offences'],
    ['catalog', 'catalogue'], ['catalogs', 'catalogues'], ['cataloged', 'catalogued'],
    ['cataloging', 'cataloguing'], ['analog', 'analogue'],
    ['gray', 'grey'], ['grays', 'greys'], ['grayish', 'greyish'],
    ['plow', 'plough'], ['plows', 'ploughs'], ['plowed', 'ploughed'],
    ['mold', 'mould'], ['molds', 'moulds'], ['moldy', 'mouldy'], ['molded', 'moulded'],
    ['smolder', 'smoulder'], ['aluminum', 'aluminium'], ['mustache', 'moustache'],
    ['pajamas', 'pyjamas'], ['cozy', 'cosy'], ['aging', 'ageing'], ['artifact', 'artefact'],
    ['artifacts', 'artefacts'], ['sulfur', 'sulphur'], ['savory', 'savoury'], ['donut', 'doughnut'],
    ['donuts', 'doughnuts'], ['skeptic', 'sceptic'], ['skeptical', 'sceptical'],
    ['skepticism', 'scepticism'], ['tidbit', 'titbit'], ['armory', 'armoury'], ['ax', 'axe'],
    ['anemia', 'anaemia'], ['anemic', 'anaemic'], ['anesthesia', 'anaesthesia'],
    ['anesthetic', 'anaesthetic'], ['esophagus', 'oesophagus'], ['estrogen', 'oestrogen'],
    ['fetus', 'foetus'], ['fetal', 'foetal'], ['hemoglobin', 'haemoglobin'],
    ['hemorrhage', 'haemorrhage'], ['leukemia', 'leukaemia'], ['diarrhea', 'diarrhoea'],
    ['pediatric', 'paediatric'], ['pediatrician', 'paediatrician'], ['orthopedic', 'orthopaedic'],
    ['archeology', 'archaeology'], ['archeologist', 'archaeologist'], ['encyclopedic', 'encyclopaedic'],
    ['maneuverable', 'manoeuvrable'], ['woolen', 'woollen'], ['practicing', 'practising'],
    ['practiced', 'practised'],
  ]
  for (const [us, uk] of words) add(us, uk)

  // Deliberately absent because British keeps the American form in some senses:
  // meter (device), tire (grow weary), curb (restrain), check, program (computing),
  // license (verb), and -ous/-ary forms such as humorous and honorary.
  return map
}

function buildUkToUs(): Map<string, string[]> {
  const map = new Map<string, string[]>()
  for (const [us, uk] of US_TO_UK) {
    const existing = map.get(uk)
    if (existing) existing.push(us)
    else map.set(uk, [us])
  }
  return map
}
