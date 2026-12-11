import { recordNamed, schema, typeNamed, type RecordType, type TypeRef } from './schema';
import type { ServerMessage } from './types';

type Bindings = Record<string, TypeRef>;

const SERVER_MESSAGE: TypeRef = { t: 'ref', nullable: false, name: 'ServerMessage' };

/**
 * The server leaves out a record's component at the empty value of its type (`ValueCodec`, whose reader takes a missing
 * one for that value): null, false, 0 of a primitive, an empty list or map. This puts each back, from the schema, so the
 * page reads the values its types promise, never undefined. It changes the message it is given.
 */
export function withEmptyValues(message: ServerMessage): ServerMessage {
  restoreValue(message, SERVER_MESSAGE, {});
  return message;
}

function restoreValue(value: unknown, type: TypeRef, bindings: Bindings) {
  if (value === null || value === undefined) {
    return;
  }
  switch (type.t) {
    case 'var': {
      const bound = type.name ? bindings[type.name] : undefined;
      if (bound) {
        restoreValue(value, bound, {});
      }
      return;
    }
    case 'list':
    case 'set':
      if (Array.isArray(value) && typeof type.of === 'object' && type.of) {
        const element = type.of;
        value.forEach((one) => restoreValue(one, element, bindings));
      }
      return;
    case 'map':
      if (typeof value === 'object' && type.value) {
        const element = type.value;
        Object.values(value).forEach((one) => restoreValue(one, element, bindings));
      }
      return;
    case 'ref': {
      if (typeof value !== 'object' || Array.isArray(value) || !type.name) {
        return;
      }
      const fields = value as Record<string, unknown>;
      const record = recordOf(fields, type.name);
      if (record) {
        const params = record.typeParams ?? [];
        const args = (type.args ?? []).map((arg) => resolve(arg, bindings));
        restoreRecord(fields, record, Object.fromEntries(params.flatMap((param, index) => (args[index] ? [[param, args[index]]] : []))));
      }
      return;
    }
    case 'cards':
      if (Array.isArray(value)) {
        value.forEach(restoreCard);
      }
      return;
    case 'card':
      restoreCard(value);
      return;
    default:
      return;
  }
}

// A deck's card, whose type the deck or pile beside it names: a constant, or a record that loses its zeros as any other
// does, e.g. the value of "Bait". Of the records, only a Skill Card has a type, and never a null one.
function restoreCard(card: unknown) {
  if (typeof card !== 'object' || card === null || Array.isArray(card)) {
    return;
  }
  const fields = card as Record<string, unknown>;
  const record = recordNamed('type' in fields ? 'SkillCard' : 'CivilianShip');
  if (record) {
    restoreRecord(fields, record, {});
  }
}

// a union's member by its tag: `kind`, or a socket message's `type`
function recordOf(fields: Record<string, unknown>, name: string): RecordType | undefined {
  const type = typeNamed(name);
  if (type?.kind === 'record') {
    return type;
  }
  if (type?.kind === 'union') {
    const tag = fields[type.discriminator];
    return typeof tag === 'string' ? recordNamed(type.discriminator === 'type' ? (schema.messages[tag] ?? '') : tag) : undefined;
  }
  return undefined;
}

function restoreRecord(fields: Record<string, unknown>, record: RecordType, bindings: Bindings) {
  const missing = record.components.some((component) => !(component.name in fields));
  for (const component of record.components) {
    const field = component.name in fields ? fields[component.name] : emptyValue(resolve(component.type, bindings));
    if (missing) {
      // in the components' order, as the server writes them, so that equal values stringify alike
      delete fields[component.name];
      fields[component.name] = field;
    }
    restoreValue(field, component.type, bindings);
  }
}

// what a missing component stands for: a null collection comes as null, so a missing one is empty
function emptyValue(type: TypeRef): unknown {
  switch (type.t) {
    case 'boolean':
      return type.nullable ? null : false;
    case 'int':
    case 'long':
      return type.nullable ? null : 0;
    case 'list':
    case 'set':
    case 'cards':
      return [];
    case 'map':
      return {};
    default:
      return null;
  }
}

function resolve(type: TypeRef, bindings: Bindings): TypeRef {
  return type.t === 'var' && type.name && bindings[type.name] ? bindings[type.name] : type;
}
