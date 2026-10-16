function _slicedToArray(r, e) { return _arrayWithHoles(r) || _iterableToArrayLimit(r, e) || _unsupportedIterableToArray(r, e) || _nonIterableRest(); }
function _nonIterableRest() { throw new TypeError("Invalid attempt to destructure non-iterable instance.\nIn order to be iterable, non-array objects must have a [Symbol.iterator]() method."); }
function _iterableToArrayLimit(r, l) { var t = null == r ? null : "undefined" != typeof Symbol && r[Symbol.iterator] || r["@@iterator"]; if (null != t) { var e, n, i, u, a = [], f = !0, o = !1; try { if (i = (t = t.call(r)).next, 0 === l) { if (Object(t) !== t) return; f = !1; } else for (; !(f = (e = i.call(t)).done) && (a.push(e.value), a.length !== l); f = !0); } catch (r) { o = !0, n = r; } finally { try { if (!f && null != t.return && (u = t.return(), Object(u) !== u)) return; } finally { if (o) throw n; } } return a; } }
function _arrayWithHoles(r) { if (Array.isArray(r)) return r; }
function _toConsumableArray(r) { return _arrayWithoutHoles(r) || _iterableToArray(r) || _unsupportedIterableToArray(r) || _nonIterableSpread(); }
function _nonIterableSpread() { throw new TypeError("Invalid attempt to spread non-iterable instance.\nIn order to be iterable, non-array objects must have a [Symbol.iterator]() method."); }
function _iterableToArray(r) { if ("undefined" != typeof Symbol && null != r[Symbol.iterator] || null != r["@@iterator"]) return Array.from(r); }
function _arrayWithoutHoles(r) { if (Array.isArray(r)) return _arrayLikeToArray(r); }
function _typeof(o) { "@babel/helpers - typeof"; return _typeof = "function" == typeof Symbol && "symbol" == typeof Symbol.iterator ? function (o) { return typeof o; } : function (o) { return o && "function" == typeof Symbol && o.constructor === Symbol && o !== Symbol.prototype ? "symbol" : typeof o; }, _typeof(o); }
function _createForOfIteratorHelper(r, e) { var t = "undefined" != typeof Symbol && r[Symbol.iterator] || r["@@iterator"]; if (!t) { if (Array.isArray(r) || (t = _unsupportedIterableToArray(r)) || e && r && "number" == typeof r.length) { t && (r = t); var _n = 0, F = function F() {}; return { s: F, n: function n() { return _n >= r.length ? { done: !0 } : { done: !1, value: r[_n++] }; }, e: function e(r) { throw r; }, f: F }; } throw new TypeError("Invalid attempt to iterate non-iterable instance.\nIn order to be iterable, non-array objects must have a [Symbol.iterator]() method."); } var o, a, u = !0; return { s: function s() { t = t.call(r); }, n: function n() { u = !0; var r = t.next(); return r.done ? { done: !0 } : { value: r.value, done: u = !1 }; }, e: function e(r) { o = !0, a = r; }, f: function f() { try { u || null == t.return || t.return(); } finally { if (o) throw a; } } }; }
function _unsupportedIterableToArray(r, a) { if (r) { if ("string" == typeof r) return _arrayLikeToArray(r, a); var t = {}.toString.call(r).slice(8, -1); return "Object" === t && r.constructor && (t = r.constructor.name), "Map" === t || "Set" === t ? Array.from(r) : "Arguments" === t || /^(?:Ui|I)nt(?:8|16|32)(?:Clamped)?Array$/.test(t) ? _arrayLikeToArray(r, a) : void 0; } }
function _arrayLikeToArray(r, a) { (null == a || a > r.length) && (a = r.length); for (var e = 0, n = Array(a); e < a; e++) n[e] = r[e]; return n; }
var CV = function () {
  var __defProp = Object.defineProperty;
  var __defProps = Object.defineProperties;
  var __getOwnPropDesc = Object.getOwnPropertyDescriptor;
  var __getOwnPropDescs = Object.getOwnPropertyDescriptors;
  var __getOwnPropNames = Object.getOwnPropertyNames;
  var __getOwnPropSymbols = Object.getOwnPropertySymbols;
  var __hasOwnProp = Object.prototype.hasOwnProperty;
  var __propIsEnum = Object.prototype.propertyIsEnumerable;
  var __defNormalProp = function __defNormalProp(obj, key, value) {
    return key in obj ? __defProp(obj, key, {
      enumerable: true,
      configurable: true,
      writable: true,
      value: value
    }) : obj[key] = value;
  };
  var __spreadValues = function __spreadValues(a, b) {
    for (var prop in b || (b = {})) if (__hasOwnProp.call(b, prop)) __defNormalProp(a, prop, b[prop]);
    if (__getOwnPropSymbols) {
      var _iterator = _createForOfIteratorHelper(__getOwnPropSymbols(b)),
        _step;
      try {
        for (_iterator.s(); !(_step = _iterator.n()).done;) {
          var prop = _step.value;
          if (__propIsEnum.call(b, prop)) __defNormalProp(a, prop, b[prop]);
        }
      } catch (err) {
        _iterator.e(err);
      } finally {
        _iterator.f();
      }
    }
    return a;
  };
  var __spreadProps = function __spreadProps(a, b) {
    return __defProps(a, __getOwnPropDescs(b));
  };
  var __require = /* @__PURE__ */function (x) {
    return typeof require !== "undefined" ? require : typeof Proxy !== "undefined" ? new Proxy(x, {
      get: function get(a, b) {
        return (typeof require !== "undefined" ? require : a)[b];
      }
    }) : x;
  }(function (x) {
    if (typeof require !== "undefined") return require.apply(this, arguments);
    throw Error('Dynamic require of "' + x + '" is not supported');
  });
  var __objRest = function __objRest(source, exclude) {
    var target = {};
    for (var prop in source) if (__hasOwnProp.call(source, prop) && exclude.indexOf(prop) < 0) target[prop] = source[prop];
    if (source != null && __getOwnPropSymbols) {
      var _iterator2 = _createForOfIteratorHelper(__getOwnPropSymbols(source)),
        _step2;
      try {
        for (_iterator2.s(); !(_step2 = _iterator2.n()).done;) {
          var prop = _step2.value;
          if (exclude.indexOf(prop) < 0 && __propIsEnum.call(source, prop)) target[prop] = source[prop];
        }
      } catch (err) {
        _iterator2.e(err);
      } finally {
        _iterator2.f();
      }
    }
    return target;
  };
  var __export = function __export(target, all) {
    for (var name in all) __defProp(target, name, {
      get: all[name],
      enumerable: true
    });
  };
  var __copyProps = function __copyProps(to, from, except, desc) {
    if (from && _typeof(from) === "object" || typeof from === "function") {
      var _iterator3 = _createForOfIteratorHelper(__getOwnPropNames(from)),
        _step3;
      try {
        var _loop = function _loop() {
          var key = _step3.value;
          if (!__hasOwnProp.call(to, key) && key !== except) __defProp(to, key, {
            get: function get() {
              return from[key];
            },
            enumerable: !(desc = __getOwnPropDesc(from, key)) || desc.enumerable
          });
        };
        for (_iterator3.s(); !(_step3 = _iterator3.n()).done;) {
          _loop();
        }
      } catch (err) {
        _iterator3.e(err);
      } finally {
        _iterator3.f();
      }
    }
    return to;
  };
  var __toCommonJS = function __toCommonJS(mod) {
    return __copyProps(__defProp({}, "__esModule", {
      value: true
    }), mod);
  };

  // ../../tmp/cvjs/entry.ts
  var entry_exports = {};
  __export(entry_exports, {
    ACCENT_PRESETS: function ACCENT_PRESETS() {
      return _ACCENT_PRESETS;
    },
    ACCREDIT_LABELS: function ACCREDIT_LABELS() {
      return _ACCREDIT_LABELS;
    },
    ATS_RISK_AR: function ATS_RISK_AR() {
      return _ATS_RISK_AR;
    },
    CAREER_BREAKS: function CAREER_BREAKS() {
      return _CAREER_BREAKS;
    },
    CAREER_BREAK_CHIPS: function CAREER_BREAK_CHIPS() {
      return _CAREER_BREAK_CHIPS;
    },
    COUNTRIES: function COUNTRIES() {
      return _COUNTRIES;
    },
    CV_PATCH_SCHEMA: function CV_PATCH_SCHEMA() {
      return _CV_PATCH_SCHEMA;
    },
    CV_STORAGE_KEY: function CV_STORAGE_KEY() {
      return _CV_STORAGE_KEY;
    },
    DEGREE_LABELS: function DEGREE_LABELS() {
      return _DEGREE_LABELS;
    },
    EMPLOYMENT_TYPES: function EMPLOYMENT_TYPES() {
      return _EMPLOYMENT_TYPES;
    },
    GENDER_OPTS: function GENDER_OPTS() {
      return _GENDER_OPTS;
    },
    GENERIC_SUMMARY_RE: function GENERIC_SUMMARY_RE() {
      return _GENERIC_SUMMARY_RE;
    },
    LANG_LEVELS: function LANG_LEVELS() {
      return _LANG_LEVELS;
    },
    MARITAL_OPTS: function MARITAL_OPTS() {
      return _MARITAL_OPTS;
    },
    MARKETS: function MARKETS() {
      return _MARKETS;
    },
    MOTION: function MOTION() {
      return motionStudio_exports;
    },
    NAJE_CV_TRUTH: function NAJE_CV_TRUTH() {
      return _NAJE_CV_TRUTH;
    },
    PERSONAS: function PERSONAS() {
      return _PERSONAS;
    },
    PHOTO_STYLES: function PHOTO_STYLES() {
      return _PHOTO_STYLES;
    },
    RAIL_STATUS_AR: function RAIL_STATUS_AR() {
      return _RAIL_STATUS_AR;
    },
    SKILL_LEVELS: function SKILL_LEVELS() {
      return _SKILL_LEVELS;
    },
    STUDIO_SECTIONS: function STUDIO_SECTIONS() {
      return _STUDIO_SECTIONS;
    },
    SUMMARY_LENGTHS: function SUMMARY_LENGTHS() {
      return _SUMMARY_LENGTHS;
    },
    SUMMARY_STYLES: function SUMMARY_STYLES() {
      return _SUMMARY_STYLES;
    },
    TEMPLATES: function TEMPLATES() {
      return _TEMPLATES;
    },
    TIP_JUMP: function TIP_JUMP() {
      return _TIP_JUMP;
    },
    accentInk: function accentInk() {
      return _accentInk;
    },
    appendSkill: function appendSkill() {
      return _appendSkill;
    },
    applyAtsMode: function applyAtsMode() {
      return _applyAtsMode;
    },
    applyCountry: function applyCountry() {
      return _applyCountry;
    },
    applyMarketDefaults: function applyMarketDefaults() {
      return _applyMarketDefaults;
    },
    applyPersonaDefaults: function applyPersonaDefaults() {
      return _applyPersonaDefaults;
    },
    atsRisk: function atsRisk() {
      return _atsRisk;
    },
    atsRiskLabel: function atsRiskLabel() {
      return _atsRiskLabel;
    },
    bulletsOf: function bulletsOf() {
      return _bulletsOf;
    },
    careerBreakSelected: function careerBreakSelected() {
      return _careerBreakSelected;
    },
    careerBreakValue: function careerBreakValue() {
      return _careerBreakValue;
    },
    careerGaps: function careerGaps() {
      return _careerGaps;
    },
    completeness: function completeness() {
      return _completeness;
    },
    cvDocxXml: function cvDocxXml() {
      return _cvDocxXml;
    },
    cvFactsForPrompt: function cvFactsForPrompt() {
      return _cvFactsForPrompt;
    },
    cvToHtml: function cvToHtml() {
      return _cvToHtml;
    },
    dateFlags: function dateFlags() {
      return _dateFlags;
    },
    demoCv: function demoCv() {
      return _demoCv;
    },
    duplicateFlags: function duplicateFlags() {
      return _duplicateFlags;
    },
    employmentLabel: function employmentLabel() {
      return _employmentLabel;
    },
    emptyAchievement: function emptyAchievement() {
      return _emptyAchievement;
    },
    emptyCertificate: function emptyCertificate() {
      return _emptyCertificate;
    },
    emptyCourse: function emptyCourse() {
      return _emptyCourse;
    },
    emptyCustomSection: function emptyCustomSection() {
      return _emptyCustomSection;
    },
    emptyCv: function emptyCv() {
      return _emptyCv;
    },
    emptyEducation: function emptyEducation() {
      return _emptyEducation;
    },
    emptyExperience: function emptyExperience() {
      return _emptyExperience;
    },
    emptyLanguage: function emptyLanguage() {
      return _emptyLanguage;
    },
    emptyProject: function emptyProject() {
      return _emptyProject;
    },
    emptyPublication: function emptyPublication() {
      return _emptyPublication;
    },
    emptySkill: function emptySkill() {
      return _emptySkill;
    },
    fileBase: function fileBase() {
      return _fileBase;
    },
    firstTwoLines: function firstTwoLines() {
      return _firstTwoLines;
    },
    gpaAdvice: function gpaAdvice() {
      return _gpaAdvice;
    },
    hydrateCv: function hydrateCv() {
      return _hydrateCv;
    },
    isDemoCv: function isDemoCv() {
      return _isDemoCv;
    },
    isGenericSummaryLine: function isGenericSummaryLine() {
      return _isGenericSummaryLine;
    },
    jobAlignment: function jobAlignment() {
      return _jobAlignment;
    },
    jobKeywordCoverage: function jobKeywordCoverage() {
      return _jobKeywordCoverage;
    },
    matchEmployment: function matchEmployment() {
      return _matchEmployment;
    },
    mergeCvPatch: function mergeCvPatch() {
      return _mergeCvPatch;
    },
    paperAccentVars: function paperAccentVars() {
      return _paperAccentVars;
    },
    patchPreviewLines: function patchPreviewLines() {
      return _patchPreviewLines;
    },
    rangeLabel: function rangeLabel() {
      return _rangeLabel;
    },
    recruiterScan: function recruiterScan() {
      return _recruiterScan;
    },
    resolveAccent: function resolveAccent() {
      return _resolveAccent;
    },
    scoreCv: function scoreCv() {
      return _scoreCv;
    },
    sectionRailStatus: function sectionRailStatus() {
      return _sectionRailStatus;
    },
    skillsNamesString: function skillsNamesString() {
      return _skillsNamesString;
    },
    summaryPolishInstruction: function summaryPolishInstruction() {
      return _summaryPolishInstruction;
    },
    tipDestination: function tipDestination() {
      return _tipDestination;
    },
    uid: function uid() {
      return _uid;
    },
    usesPaperAccent: function usesPaperAccent() {
      return _usesPaperAccent;
    },
    weakPhraseFlags: function weakPhraseFlags() {
      return _weakPhraseFlags;
    }
  });

  // ../naje-qv/src/lib/cvStudio.ts
  var _DEGREE_LABELS = {
    high_school: {
      ar: "\u062B\u0627\u0646\u0648\u064A\u0629 \u0639\u0627\u0645\u0629",
      en: "High School"
    },
    diploma: {
      ar: "\u062F\u0628\u0644\u0648\u0645",
      en: "Diploma"
    },
    bachelor: {
      ar: "\u0628\u0643\u0627\u0644\u0648\u0631\u064A\u0648\u0633",
      en: "Bachelor"
    },
    master: {
      ar: "\u0645\u0627\u062C\u0633\u062A\u064A\u0631",
      en: "Master"
    },
    phd: {
      ar: "\u062F\u0643\u062A\u0648\u0631\u0627\u0647",
      en: "PhD"
    },
    board: {
      ar: "\u0628\u0648\u0631\u062F / \u0632\u0645\u0627\u0644\u0629",
      en: "Board / Fellowship"
    },
    other: {
      ar: "\u0623\u062E\u0631\u0649",
      en: "Other"
    }
  };
  var _ACCREDIT_LABELS = {
    yes: {
      ar: "\u0645\u0639\u062A\u0645\u062F\u0629",
      en: "Accredited"
    },
    no: {
      ar: "\u063A\u064A\u0631 \u0645\u0639\u062A\u0645\u062F\u0629",
      en: "Not accredited"
    },
    internal: {
      ar: "\u062F\u0648\u0631\u0629 \u062F\u0627\u062E\u0644\u064A\u0629 \u0644\u0644\u062C\u0647\u0629",
      en: "Internal / in-house"
    }
  };
  var _LANG_LEVELS = [{
    id: "native",
    ar: "\u0644\u063A\u0629 \u0623\u0645",
    en: "Native"
  }, {
    id: "c2",
    ar: "\u0625\u062A\u0642\u0627\u0646 C2",
    en: "C2 Mastery"
  }, {
    id: "c1",
    ar: "\u0645\u062A\u0642\u062F\u0645 C1",
    en: "C1 Advanced"
  }, {
    id: "b2",
    ar: "\u0641\u0648\u0642 \u0627\u0644\u0645\u062A\u0648\u0633\u0637 B2",
    en: "B2 Upper-int."
  }, {
    id: "b1",
    ar: "\u0645\u062A\u0648\u0633\u0637 B1",
    en: "B1 Intermediate"
  }, {
    id: "a2",
    ar: "\u0623\u0633\u0627\u0633\u064A A2",
    en: "A2 Elementary"
  }];
  var _GENDER_OPTS = [{
    id: "",
    ar: "\u0628\u062F\u0648\u0646 \u0630\u0643\u0631",
    en: "Omit"
  }, {
    id: "male",
    ar: "\u0630\u0643\u0631",
    en: "Male"
  }, {
    id: "female",
    ar: "\u0623\u0646\u062B\u0649",
    en: "Female"
  }];
  var _MARITAL_OPTS = [{
    id: "",
    ar: "\u0628\u062F\u0648\u0646 \u0630\u0643\u0631",
    en: "Omit"
  }, {
    id: "single",
    ar: "\u0623\u0639\u0632\u0628 / \u0639\u0632\u0628\u0627\u0621",
    en: "Single"
  }, {
    id: "married",
    ar: "\u0645\u062A\u0632\u0648\u062C / \u0645\u062A\u0632\u0648\u062C\u0629",
    en: "Married"
  }];
  var _PERSONAS = [{
    id: "student",
    ar: "\u0637\u0627\u0644\u0628",
    en: "Student",
    hint: "\u0627\u0644\u062A\u0639\u0644\u064A\u0645 \u0648\u0627\u0644\u0645\u0634\u0627\u0631\u064A\u0639 \u0623\u0648\u0644\u0627\u064B"
  }, {
    id: "graduate",
    ar: "\u062E\u0631\u0651\u064A\u062C",
    en: "Graduate",
    hint: "\u062A\u062F\u0631\u064A\u0628 + \u0645\u0634\u0627\u0631\u064A\u0639 + \u0645\u0647\u0627\u0631\u0627\u062A"
  }, {
    id: "employee",
    ar: "\u0645\u0648\u0638\u0641",
    en: "Professional",
    hint: "\u062E\u0628\u0631\u0629 \u062B\u0645 \u0645\u0647\u0627\u0631\u0627\u062A"
  }, {
    id: "switcher",
    ar: "\u0623\u063A\u064A\u0651\u0631 \u0645\u062C\u0627\u0644\u064A",
    en: "Career change",
    hint: "\u0646\u0642\u0644 \u0627\u0644\u0645\u0647\u0627\u0631\u0627\u062A \u0628\u0635\u062F\u0642"
  }, {
    id: "freelancer",
    ar: "\u0645\u0633\u062A\u0642\u0644",
    en: "Freelancer",
    hint: "\u0639\u0645\u0644\u0627\u0621 \u0648\u0645\u0634\u0627\u0631\u064A\u0639 \u0644\u0627 \u0634\u0631\u0643\u0629 \u0648\u0627\u062D\u062F\u0629"
  }, {
    id: "manager",
    ar: "\u0645\u062F\u064A\u0631",
    en: "Manager",
    hint: "\u0642\u064A\u0627\u062F\u0629 \u0648\u0623\u0631\u0642\u0627\u0645"
  }, {
    id: "specialist",
    ar: "\u0645\u062E\u062A\u0635",
    en: "Specialist",
    hint: "\u0639\u0645\u0642 \u062A\u0642\u0646\u064A"
  }, {
    id: "no_experience",
    ar: "\u0628\u062F\u0648\u0646 \u062E\u0628\u0631\u0629 \u0628\u0639\u062F",
    en: "No experience",
    hint: "\u062F\u0631\u0627\u0633\u0629\u060C \u062A\u0637\u0648\u0639\u060C \u062F\u0648\u0631\u0627\u062A"
  }];
  var _COUNTRIES = [{
    id: "SA",
    ar: "\u0627\u0644\u0633\u0639\u0648\u062F\u064A\u0629",
    market: "gulf"
  }, {
    id: "AE",
    ar: "\u0627\u0644\u0625\u0645\u0627\u0631\u0627\u062A",
    market: "gulf"
  }, {
    id: "QA",
    ar: "\u0642\u0637\u0631",
    market: "gulf"
  }, {
    id: "KW",
    ar: "\u0627\u0644\u0643\u0648\u064A\u062A",
    market: "gulf"
  }, {
    id: "BH",
    ar: "\u0627\u0644\u0628\u062D\u0631\u064A\u0646",
    market: "gulf"
  }, {
    id: "OM",
    ar: "\u0639\u064F\u0645\u0627\u0646",
    market: "gulf"
  }, {
    id: "EG",
    ar: "\u0645\u0635\u0631",
    market: "ats"
  }, {
    id: "JO",
    ar: "\u0627\u0644\u0623\u0631\u062F\u0646",
    market: "ats"
  }, {
    id: "INTL",
    ar: "\u062F\u0648\u0644\u064A / \u0634\u0631\u0643\u0627\u062A \u0639\u0627\u0644\u0645\u064A\u0629",
    market: "ats"
  }];
  var _TEMPLATES = [{
    id: "naje",
    ar: "\u0646\u0648\u0627\u0629 \u0646\u0627\u062C\u064A",
    en: "Naje Core",
    hint: "\u0639\u0645\u0648\u062F \u0648\u0627\u062D\u062F \xB7 \u064A\u0645\u0631\u0651 ATS \u0648\u062C\u062F\u0627\u0631\u0627\u062A",
    ats: true
  }, {
    id: "gulf",
    ar: "\u0627\u0644\u062E\u0644\u064A\u062C",
    en: "Gulf",
    hint: "\u0635\u0648\u0631\u0629 + \u062C\u0646\u0633\u064A\u0629 + \u0625\u0642\u0627\u0645\u0629 \u2014 \u0627\u0644\u0645\u0639\u064A\u0627\u0631 \u0627\u0644\u0645\u062D\u0644\u064A",
    ats: false
  }, {
    id: "jadarat",
    ar: "\u062C\u062F\u0627\u0631\u0627\u062A",
    en: "Jadarat",
    hint: "\u0639\u0646\u0627\u0648\u064A\u0646 \u0642\u064A\u0627\u0633\u064A\u0629 \u0648\u0646\u0635 \u062D\u0642\u064A\u0642\u064A \u0644\u0644\u0642\u0637\u0627\u0639 \u0627\u0644\u062D\u0643\u0648\u0645\u064A",
    ats: true
  }, {
    id: "gold",
    ar: "\u0630\u0647\u0628\u064A \u062A\u0646\u0641\u064A\u0630\u064A",
    en: "Executive Gold",
    hint: "\u0644\u0643\u0628\u0627\u0631 \u0627\u0644\u0645\u062E\u062A\u0635\u064A\u0646 \u0648\u0627\u0644\u0639\u0631\u0648\u0636 \u0623\u0645\u0627\u0645 \u0625\u0646\u0633\u0627\u0646",
    ats: false
  }, {
    id: "modern",
    ar: "\u062D\u062F\u064A\u062B",
    en: "Modern",
    hint: "\u0634\u0631\u064A\u0637 \u062C\u0627\u0646\u0628\u064A \u2014 \u0644\u0644\u062A\u0633\u0644\u064A\u0645 \u0627\u0644\u064A\u062F\u0648\u064A \u0644\u0627 \u0644\u0644\u0622\u0644\u0627\u062A",
    ats: false
  }, {
    id: "academic",
    ar: "\u0623\u0643\u0627\u062F\u064A\u0645\u064A",
    en: "Academic",
    hint: "\u0627\u0644\u062A\u0639\u0644\u064A\u0645 \u0648\u0627\u0644\u0645\u0639\u062F\u0644 \u0648\u0627\u0644\u0634\u0647\u0627\u062F\u0627\u062A \u0623\u0648\u0644\u0627\u064B",
    ats: true
  }];
  var _MARKETS = [{
    id: "gulf",
    ar: "\u0627\u0644\u062E\u0644\u064A\u062C",
    hint: "\u0635\u0648\u0631\u0629 \u0645\u0647\u0646\u064A\u0629\u060C \u062C\u0646\u0633\u064A\u0629\u060C \u0625\u0642\u0627\u0645\u0629\u060C \u0625\u0634\u0639\u0627\u0631. \u0635\u0641\u062D\u062A\u0627\u0646 \u0645\u0642\u0628\u0648\u0644\u062A\u0627\u0646."
  }, {
    id: "ats",
    ar: "\u0634\u0631\u0643\u0627\u062A \u0639\u0627\u0644\u0645\u064A\u0629 / ATS",
    hint: "\u0628\u062F\u0648\u0646 \u0635\u0648\u0631\u0629 \u0648\u0644\u0627 \u0639\u0645\u0631. \u0639\u0645\u0648\u062F \u0648\u0627\u062D\u062F. \u0643\u0644\u0645\u0627\u062A \u0627\u0644\u0625\u0639\u0644\u0627\u0646."
  }, {
    id: "jadarat",
    ar: "\u062C\u062F\u0627\u0631\u0627\u062A / \u062D\u0643\u0648\u0645\u064A",
    hint: "\u0646\u0635 \u0642\u0627\u0628\u0644 \u0644\u0644\u0646\u0633\u062E\u060C \u062A\u0648\u0627\u0631\u064A\u062E \u0634\u0647\u0631/\u0633\u0646\u0629\u060C \u0639\u0646\u0627\u0648\u064A\u0646 \u0642\u064A\u0627\u0633\u064A\u0629."
  }, {
    id: "creative",
    ar: "\u0625\u0628\u062F\u0627\u0639\u064A / \u062A\u0633\u0644\u064A\u0645 \u064A\u062F\u0648\u064A",
    hint: "\u0644\u0644\u062A\u0635\u0645\u064A\u0645 \u0648\u0627\u0644\u0636\u064A\u0627\u0641\u0629 \u062D\u064A\u0646 \u064A\u0641\u062A\u062D \u0627\u0644\u0645\u0644\u0641 \u0625\u0646\u0633\u0627\u0646 \u0644\u0627 \u0622\u0644\u0629."
  }];
  var _SUMMARY_STYLES = [{
    id: "executive",
    ar: "\u062A\u0646\u0641\u064A\u0630\u064A",
    hint: "\u0642\u064A\u0627\u062F\u0629 \u0648\u0646\u062A\u0627\u0626\u062C \u0645\u0630\u0643\u0648\u0631\u0629 \u0641\u0642\u0637"
  }, {
    id: "technical",
    ar: "\u062A\u0642\u0646\u064A",
    hint: "\u0623\u062F\u0648\u0627\u062A \u0648\u0645\u062C\u0627\u0644 \u0628\u0644\u0627 \u0645\u0628\u0627\u0644\u063A\u0629"
  }, {
    id: "academic",
    ar: "\u0623\u0643\u0627\u062F\u064A\u0645\u064A",
    hint: "\u062A\u062E\u0635\u0635 \u0648\u0645\u0646\u0647\u062C \u0628\u062D\u062B"
  }, {
    id: "creative",
    ar: "\u0625\u0628\u062F\u0627\u0639\u064A",
    hint: "\u0635\u0648\u062A \u0648\u0627\u0636\u062D \u0628\u0644\u0627 \u0632\u062E\u0631\u0641\u0629 \u0641\u0627\u0631\u063A\u0629"
  }, {
    id: "beginner",
    ar: "\u0645\u0628\u062A\u062F\u0626",
    hint: "\u062F\u0631\u0627\u0633\u0629 \u0648\u0645\u0634\u0627\u0631\u064A\u0639 \u0648\u062A\u062F\u0631\u064A\u0628"
  }, {
    id: "switcher",
    ar: "\u062A\u063A\u064A\u064A\u0631 \u0645\u062C\u0627\u0644",
    hint: "\u0646\u0642\u0644 \u0645\u0647\u0627\u0631\u0627\u062A \u0628\u0635\u062F\u0642"
  }];
  var _SUMMARY_LENGTHS = [{
    id: "two",
    ar: "\u0633\u0637\u0631\u0627\u0646",
    hint: "\u062C\u0645\u0644\u062A\u0627\u0646 \u0642\u0635\u064A\u0631\u062A\u0627\u0646"
  }, {
    id: "three",
    ar: "3 \u0623\u0633\u0637\u0631",
    hint: "\u0627\u0644\u0645\u0639\u064A\u0627\u0631 \u0644\u0645\u0633\u062D \u0627\u0644\u06406 \u062B\u0648\u0627\u0646\u064D"
  }, {
    id: "detailed",
    ar: "\u0645\u0641\u0635\u0651\u0644",
    hint: "4\u20135 \u0623\u0633\u0637\u0631 \u0643\u062D\u062F \u0623\u0642\u0635\u0649"
  }];
  var _PHOTO_STYLES = [{
    id: "natural",
    ar: "\u0637\u0628\u064A\u0639\u064A",
    en: "Natural"
  }, {
    id: "corporate",
    ar: "\u0634\u0631\u0643\u0627\u062A",
    en: "Corporate"
  }, {
    id: "executive",
    ar: "\u062A\u0646\u0641\u064A\u0630\u064A",
    en: "Executive"
  }, {
    id: "creative",
    ar: "\u0625\u0628\u062F\u0627\u0639\u064A",
    en: "Creative"
  }, {
    id: "minimal",
    ar: "\u0647\u0627\u062F\u0626",
    en: "Minimal"
  }];
  var _SKILL_LEVELS = [{
    id: "beginner",
    ar: "\u0645\u0628\u062A\u062F\u0626",
    en: "Beginner"
  }, {
    id: "intermediate",
    ar: "\u0645\u062A\u0648\u0633\u0637",
    en: "Intermediate"
  }, {
    id: "advanced",
    ar: "\u0645\u062A\u0642\u062F\u0645",
    en: "Advanced"
  }, {
    id: "expert",
    ar: "\u062E\u0628\u064A\u0631",
    en: "Expert"
  }];
  var _EMPLOYMENT_TYPES = [{
    id: "full_time",
    ar: "\u062F\u0648\u0627\u0645 \u0643\u0627\u0645\u0644",
    en: "Full-time"
  }, {
    id: "part_time",
    ar: "\u062C\u0632\u0626\u064A",
    en: "Part-time"
  }, {
    id: "contract",
    ar: "\u0639\u0642\u062F",
    en: "Contract"
  }, {
    id: "intern",
    ar: "\u062A\u062F\u0631\u064A\u0628",
    en: "Internship"
  }, {
    id: "freelance",
    ar: "\u0645\u0633\u062A\u0642\u0644",
    en: "Freelance"
  }];
  function _matchEmployment(raw) {
    if (!raw) return void 0;
    return _EMPLOYMENT_TYPES.find(function (row) {
      return row.id === raw || row.ar === raw || row.en === raw;
    });
  }
  function _employmentLabel(raw, lang) {
    if (!raw) return "";
    var hit = _matchEmployment(raw);
    if (!hit) return raw;
    return lang === "en" ? hit.en : hit.ar;
  }
  var _CAREER_BREAKS = [{
    id: "study",
    ar: "\u062F\u0631\u0627\u0633\u0629",
    en: "Study"
  }, {
    id: "freelance",
    ar: "\u0639\u0645\u0644 \u062D\u0631",
    en: "Freelance"
  }, {
    id: "family",
    ar: "\u0639\u0627\u0626\u0644\u0629",
    en: "Family"
  }, {
    id: "travel",
    ar: "\u0633\u0641\u0631",
    en: "Travel"
  }, {
    id: "search",
    ar: "\u0628\u062D\u062B \u0639\u0646 \u0639\u0645\u0644",
    en: "Job search"
  }, {
    id: "personal",
    ar: "\u0645\u0634\u0631\u0648\u0639 \u0634\u062E\u0635\u064A",
    en: "Personal project"
  }, {
    id: "omit",
    ar: "\u0623\u0641\u0636\u0644 \u0639\u062F\u0645 \u0627\u0644\u0634\u0631\u062D",
    en: "Prefer not to explain"
  }];
  function _careerBreakSelected(stored, item) {
    var s = (stored || "").trim();
    return s === item.id || s === item.ar || s === item.en;
  }
  function _careerBreakValue(item, lang) {
    if (item.id === "omit") return "\u0623\u0641\u0636\u0644 \u0639\u062F\u0645 \u0627\u0644\u0634\u0631\u062D";
    return lang === "en" ? item.en : item.ar;
  }
  var _CAREER_BREAK_CHIPS = ["\u062F\u0631\u0627\u0633\u0629", "\u0639\u0645\u0644 \u062D\u0631", "\u0639\u0627\u0626\u0644\u0629", "\u0633\u0641\u0631", "\u0628\u062D\u062B \u0639\u0646 \u0639\u0645\u0644", "\u0645\u0634\u0631\u0648\u0639 \u0634\u062E\u0635\u064A", "\u0623\u0641\u0636\u0644 \u0639\u062F\u0645 \u0627\u0644\u0634\u0631\u062D"];
  var _ACCENT_PRESETS = [{
    id: "gold",
    hex: "#c4a35a",
    ar: "\u0630\u0647\u0628\u064A"
  }, {
    id: "navy",
    hex: "#1b365d",
    ar: "\u0643\u062D\u0644\u064A"
  }, {
    id: "charcoal",
    hex: "#3f3f46",
    ar: "\u0641\u062D\u0645\u064A"
  }, {
    id: "burgundy",
    hex: "#7a1f2b",
    ar: "\u062E\u0645\u0631\u064A"
  }, {
    id: "sand",
    hex: "#c2b280",
    ar: "\u0631\u0645\u0644\u064A"
  }];
  var _STUDIO_SECTIONS = [{
    id: "cv-sec-identity",
    ar: "\u0647\u0648\u064A\u0629",
    tick: "name"
  }, {
    id: "cv-sec-contact",
    ar: "\u062A\u0648\u0627\u0635\u0644",
    tick: "contact"
  }, {
    id: "cv-sec-market",
    ar: "\u0633\u0648\u0642"
  }, {
    id: "cv-sec-experience",
    ar: "\u062E\u0628\u0631\u0629",
    tick: "exp"
  }, {
    id: "cv-sec-education",
    ar: "\u062A\u0639\u0644\u064A\u0645",
    tick: "edu"
  }, {
    id: "cv-sec-skills",
    ar: "\u0645\u0647\u0627\u0631\u0627\u062A",
    tick: "skills"
  }, {
    id: "cv-sec-languages",
    ar: "\u0644\u063A\u0627\u062A"
  }, {
    id: "cv-sec-projects",
    ar: "\u0645\u0634\u0627\u0631\u064A\u0639"
  }, {
    id: "cv-sec-extra",
    ar: "\u0625\u0636\u0627\u0641\u064A",
    tick: "certs"
  }, {
    id: "cv-sec-template",
    ar: "\u062A\u0635\u0645\u064A\u0645"
  }];
  var _GENERIC_SUMMARY_RE = /شغوف|ديناميكي|نتائج مثبتة|باحث عن عمل|محترف نتائج|passionate|results-?driven|highly motivated|team player|dedicated professional|seeking a position|looking for an opportunity|self-starter/i;
  function _usesPaperAccent(template) {
    return template === "gulf" || template === "gold" || template === "modern";
  }
  function _resolveAccent(cv) {
    var hex = (cv.accentColor || "").trim();
    if (/^#([0-9a-f]{6})$/i.test(hex)) return hex;
    return "#c4a35a";
  }
  function _accentInk(hex) {
    var n = hex.replace("#", "");
    if (n.length !== 6) return "#8a6a28";
    var r = Math.round(parseInt(n.slice(0, 2), 16) * 0.72);
    var g = Math.round(parseInt(n.slice(2, 4), 16) * 0.72);
    var b = Math.round(parseInt(n.slice(4, 6), 16) * 0.72);
    return "#".concat([r, g, b].map(function (x) {
      return x.toString(16).padStart(2, "0");
    }).join(""));
  }
  function _paperAccentVars(cv) {
    if (!_usesPaperAccent(cv.template)) return {
      accent: "#c4a35a",
      ink: "#8a6a28"
    };
    var accent = _resolveAccent(cv);
    return {
      accent: accent,
      ink: _accentInk(accent)
    };
  }
  function _emptySkill() {
    return {
      id: _uid(),
      name: "",
      level: "intermediate",
      evidence: ""
    };
  }
  function _skillsNamesString(list) {
    var fallback = arguments.length > 1 && arguments[1] !== undefined ? arguments[1] : "";
    if (!(list == null ? void 0 : list.length)) return fallback;
    var names = list.map(function (s) {
      return s.name.trim();
    }).filter(Boolean);
    return names.length ? names.join("\u060C ") : fallback;
  }
  function _isGenericSummaryLine(line) {
    var s = line.trim();
    if (!s) return false;
    if (s.length < 22) return true;
    return _GENERIC_SUMMARY_RE.test(s);
  }
  function parseYm(s) {
    var t = (s || "").trim();
    var iso = t.match(/^(\d{4})-(\d{1,2})/);
    if (iso) return Number(iso[1]) * 12 + Number(iso[2]);
    var year = t.match(/^(\d{4})$/);
    if (year) return Number(year[1]) * 12 + 6;
    var dmy = t.match(/^(\d{1,2})[/.](\d{4})$/);
    if (dmy) return Number(dmy[2]) * 12 + Number(dmy[1]);
    return null;
  }
  function nowYm() {
    var d = /* @__PURE__ */new Date();
    return d.getFullYear() * 12 + (d.getMonth() + 1);
  }
  function _careerGaps(cv) {
    var _a;
    var items = cv.experiences.filter(function (e) {
      return (e.title.trim() || e.company.trim()) && e.start.trim();
    }).map(function (e) {
      return {
        label: e.title.trim() || e.company.trim(),
        start: parseYm(e.start),
        end: e.current ? nowYm() : parseYm(e.end),
        current: e.current
      };
    }).filter(function (e) {
      return e.start != null;
    }).sort(function (a, b) {
      return a.start - b.start;
    });
    var gaps = [];
    for (var i = 0; i < items.length - 1; i++) {
      var end = (_a = items[i].end) != null ? _a : items[i].start;
      var months = items[i + 1].start - end;
      if (months > 12) gaps.push({
        months: months,
        after: items[i].label,
        before: items[i + 1].label
      });
    }
    var last = items[items.length - 1];
    if (last && !last.current && last.end != null) {
      var _months = nowYm() - last.end;
      if (_months > 12) gaps.push({
        months: _months,
        after: last.label,
        before: "\u0627\u0644\u0622\u0646"
      });
    }
    return gaps;
  }
  function _recruiterScan(cv) {
    var two = _firstTwoLines(cv);
    var dated = cv.experiences.filter(function (e) {
      return e.title.trim() || e.company.trim();
    });
    var missingDates = dated.some(function (e) {
      return !e.start.trim();
    });
    return {
      name: two.name.length >= 3 ? "ok" : "empty",
      headline: two.headline.length >= 4 ? "ok" : "empty",
      summaryFirst: !two.summaryFirst ? "empty" : _isGenericSummaryLine(two.summaryFirst) ? "generic" : "ok",
      dates: dated.length && missingDates ? "missing" : "ok"
    };
  }
  function _summaryPolishInstruction(cv) {
    var style = _SUMMARY_STYLES.find(function (s) {
      return s.id === cv.summaryStyle;
    }) || _SUMMARY_STYLES[0];
    var length = _SUMMARY_LENGTHS.find(function (s) {
      return s.id === cv.summaryLength;
    }) || _SUMMARY_LENGTHS[1];
    var lengthRule = cv.summaryLength === "two" ? "\u062C\u0645\u0644\u062A\u0627\u0646 \u0642\u0635\u064A\u0631\u062A\u0627\u0646 \u0641\u0642\u0637." : cv.summaryLength === "detailed" ? "4\u20135 \u0623\u0633\u0637\u0631 \u0643\u062D\u062F \u0623\u0642\u0635\u0649\u060C \u0628\u0644\u0627 \u062C\u062F\u0627\u0631 \u0646\u0635\u064A." : "3 \u0623\u0633\u0637\u0631 \u0628\u0627\u0644\u0636\u0628\u0637.";
    return "\u0623\u0639\u062F \u0635\u064A\u0627\u063A\u0629 \u0627\u0644\u0645\u0644\u062E\u0635 \u0628\u0623\u0633\u0644\u0648\u0628 \xAB".concat(style.ar, "\xBB (").concat(style.hint, "). \u0627\u0644\u0637\u0648\u0644: ").concat(length.ar, " \u2014 ").concat(lengthRule, "\n\u0625\u0646 \u0644\u0645 \u064A\u0648\u062C\u062F \u0631\u0642\u0645 \u0641\u064A \u0627\u0644\u0646\u0635 \u0627\u0644\u0623\u0635\u0644\u064A \u0644\u0627 \u062A\u0636\u0641 \u0631\u0642\u0645\u0627\u064B \u0648\u0644\u0627 \u0646\u0633\u0628\u0629 \u0648\u0644\u0627 \u0639\u062F\u062F \u0633\u0646\u0648\u0627\u062A. \u0628\u0644\u0627 \u0643\u0644\u064A\u0634\u064A\u0647\u0627\u062A (\u0634\u063A\u0648\u0641\u060C \u0645\u062D\u062A\u0631\u0641\u060C \u062F\u064A\u0646\u0627\u0645\u064A\u0643\u064A\u060C \u0646\u062A\u0627\u0626\u062C \u0645\u062B\u0628\u062A\u0629). \u0623\u0631\u062C\u0639 \u0627\u0644\u0646\u0635 \u0641\u0642\u0637.");
  }
  function _applyAtsMode(cv, on) {
    if (on) {
      var keepJadarat = cv.market === "jadarat" || cv.template === "jadarat";
      return __spreadProps(__spreadValues({}, cv), {
        atsMode: true,
        template: keepJadarat ? "jadarat" : "naje",
        showPhoto: false,
        showPersonal: false
      });
    }
    return __spreadProps(__spreadValues({}, cv), {
      atsMode: false
    });
  }
  function _uid() {
    return Math.random().toString(36).slice(2, 10);
  }
  function _emptyExperience() {
    return {
      id: _uid(),
      title: "",
      company: "",
      city: "",
      start: "",
      end: "",
      current: false,
      bullets: "",
      employmentType: ""
    };
  }
  function _emptyEducation() {
    return {
      id: _uid(),
      school: "",
      degreeLevel: "bachelor",
      field: "",
      gpa: "",
      gpaScale: "5",
      year: "",
      honors: "",
      showGpa: true
    };
  }
  function _emptyCourse() {
    return {
      id: _uid(),
      name: "",
      issuer: "",
      year: "",
      hours: "",
      accredited: "",
      gained: "",
      providerType: ""
    };
  }
  function _emptyCertificate() {
    return {
      id: _uid(),
      name: "",
      issuer: "",
      year: "",
      idNumber: "",
      expires: "",
      url: "",
      status: ""
    };
  }
  function _emptyLanguage() {
    return {
      id: _uid(),
      name: "",
      level: "b2"
    };
  }
  function _emptyProject() {
    return {
      id: _uid(),
      name: "",
      role: "",
      year: "",
      detail: "",
      link: ""
    };
  }
  function _emptyAchievement() {
    return {
      id: _uid(),
      title: "",
      org: "",
      year: "",
      detail: ""
    };
  }
  function _emptyPublication() {
    return {
      id: _uid(),
      title: "",
      venue: "",
      year: "",
      doi: ""
    };
  }
  function _emptyCustomSection() {
    return {
      id: _uid(),
      title: "",
      body: ""
    };
  }
  function _emptyCv() {
    return {
      fullName: "",
      headline: "",
      summary: "",
      targetRole: "",
      jobPosting: "",
      photo: null,
      photoEnhanced: false,
      email: "",
      phone: "",
      city: "",
      country: "",
      linkedin: "",
      portfolio: "",
      github: "",
      nationality: "",
      dob: "",
      age: "",
      gender: "",
      marital: "",
      visa: "",
      license: "",
      notice: "",
      availability: "",
      skills: "",
      military: "",
      volunteer: "",
      references: "",
      showPhoto: true,
      showPersonal: true,
      experiences: [_emptyExperience()],
      education: [_emptyEducation()],
      courses: [],
      certificates: [],
      languages: [{
        id: _uid(),
        name: "\u0627\u0644\u0639\u0631\u0628\u064A\u0629",
        level: "native"
      }, {
        id: _uid(),
        name: "English",
        level: "b2"
      }],
      projects: [],
      achievements: [],
      publications: [],
      customSections: [],
      market: "gulf",
      lang: "ar",
      template: "gulf",
      persona: "employee",
      targetCountry: "SA",
      wizardDone: false,
      coverLetter: "",
      linkedinAbout: "",
      shortBio: "",
      summaryStyle: "executive",
      summaryLength: "three",
      photoStyle: "natural",
      skillsList: [],
      careerBreak: "",
      atsMode: false,
      accentColor: "#c4a35a"
    };
  }
  function _demoCv() {
    return __spreadProps(__spreadValues({}, _emptyCv()), {
      wizardDone: true,
      fullName: "\u0645\u062B\u0627\u0644 \u0646\u0627\u062C\u064A (\u0628\u064A\u0627\u0646\u0627\u062A \u062A\u062C\u0631\u064A\u0628\u064A\u0629)",
      headline: "\u0623\u062E\u0635\u0627\u0626\u064A \u0645\u0648\u0627\u0631\u062F \u0628\u0634\u0631\u064A\u0629",
      summary: "\u0623\u062E\u0635\u0627\u0626\u064A \u0645\u0648\u0627\u0631\u062F \u0628\u0634\u0631\u064A\u0629 \u0628\u062E\u0628\u0631\u0629 5 \u0633\u0646\u0648\u0627\u062A \u0641\u064A \u0627\u0644\u062A\u0648\u0638\u064A\u0641 \u0648\u0627\u0644\u0627\u0645\u062A\u062B\u0627\u0644\u060C \u0623\u063A\u0644\u0642 40 \u0648\u0638\u064A\u0641\u0629 \u0633\u0646\u0648\u064A\u0627\u064B \u0648\u062E\u0641\u0651\u0636 \u0632\u0645\u0646 \u0627\u0644\u062A\u0648\u0638\u064A\u0641 22\u066A \u0639\u0628\u0631 \u0645\u0633\u0627\u0631 \u0645\u0642\u0627\u0628\u0644\u0627\u062A \u0645\u0648\u062D\u0651\u062F.",
      targetRole: "\u0623\u062E\u0635\u0627\u0626\u064A \u0627\u0633\u062A\u0642\u0637\u0627\u0628 \u0645\u0648\u0627\u0647\u0628",
      email: "demo@naje.ai",
      phone: "+966500000000",
      city: "\u0627\u0644\u0631\u064A\u0627\u0636",
      country: "\u0627\u0644\u0633\u0639\u0648\u062F\u064A\u0629",
      nationality: "\u0633\u0639\u0648\u062F\u064A",
      visa: "\u0645\u0648\u0627\u0637\u0646",
      notice: "30 \u064A\u0648\u0645\u0627\u064B",
      skills: "\u0627\u0633\u062A\u0642\u0637\u0627\u0628\u060C \u0645\u0642\u0627\u0628\u0644\u0627\u062A \u0633\u0644\u0648\u0643\u064A\u0629\u060C Excel\u060C \u0623\u0646\u0638\u0645\u0629 ATS\u060C \u062A\u0648\u0627\u0635\u0644",
      experiences: [{
        id: _uid(),
        title: "\u0623\u062E\u0635\u0627\u0626\u064A \u062A\u0648\u0638\u064A\u0641",
        company: "\u0634\u0631\u0643\u0629 \u0646\u0645\u0648\u0630\u062C\u064A\u0629",
        city: "\u0627\u0644\u0631\u064A\u0627\u0636",
        start: "2021-03",
        end: "",
        current: true,
        bullets: "\u0623\u062F\u0631\u062A \u0645\u0633\u0627\u0631 \u062A\u0648\u0638\u064A\u0641 \u0644\u0640 6 \u0625\u062F\u0627\u0631\u0627\u062A \u0648\u0623\u063A\u0644\u0642\u062A 40 \u0634\u0627\u063A\u0631\u0627\u064B \u0633\u0646\u0648\u064A\u0627\u064B.\n\u062E\u0641\u0651\u0636\u062A \u0632\u0645\u0646 \u0627\u0644\u062A\u0648\u0638\u064A\u0641 \u0645\u0646 48 \u0625\u0644\u0649 37 \u064A\u0648\u0645\u0627\u064B \u0639\u0628\u0631 \u062F\u0644\u064A\u0644 \u0645\u0642\u0627\u0628\u0644\u0627\u062A \u0645\u0648\u062D\u0651\u062F.",
        employmentType: "\u062F\u0648\u0627\u0645 \u0643\u0627\u0645\u0644"
      }],
      education: [{
        id: _uid(),
        school: "\u062C\u0627\u0645\u0639\u0629 \u0627\u0644\u0645\u0644\u0643 \u0633\u0639\u0648\u062F",
        degreeLevel: "bachelor",
        field: "\u0625\u062F\u0627\u0631\u0629 \u0623\u0639\u0645\u0627\u0644",
        gpa: "4.2",
        gpaScale: "5",
        year: "2020",
        honors: "",
        showGpa: true
      }],
      market: "gulf",
      template: "gulf",
      persona: "employee",
      targetCountry: "SA",
      lang: "ar"
    });
  }
  function _applyMarketDefaults(cv, market) {
    if (market === "gulf") {
      return __spreadProps(__spreadValues({}, cv), {
        market: market,
        template: cv.template === "naje" || cv.template === "jadarat" ? "gulf" : cv.template,
        showPhoto: true,
        showPersonal: true,
        atsMode: false
      });
    }
    if (market === "ats") {
      return __spreadProps(__spreadValues({}, cv), {
        market: market,
        template: "naje",
        showPhoto: false,
        showPersonal: false,
        atsMode: true
      });
    }
    if (market === "jadarat") {
      return __spreadProps(__spreadValues({}, cv), {
        market: market,
        lang: "ar",
        template: "jadarat",
        showPhoto: false,
        showPersonal: false,
        atsMode: true
      });
    }
    return __spreadProps(__spreadValues({}, cv), {
      market: market,
      template: cv.template === "naje" ? "gold" : cv.template,
      showPhoto: true,
      showPersonal: true,
      atsMode: false
    });
  }
  function _applyPersonaDefaults(cv, persona) {
    var next = __spreadProps(__spreadValues({}, cv), {
      persona: persona
    });
    if (persona === "student" || persona === "graduate" || persona === "no_experience") {
      next.template = cv.market === "gulf" ? "gulf" : "academic";
    } else if (persona === "manager") {
      next.template = cv.market === "ats" || cv.market === "jadarat" ? "naje" : "gold";
    }
    return next;
  }
  function _applyCountry(cv, country) {
    var row = _COUNTRIES.find(function (c) {
      return c.id === country;
    });
    var market = (row == null ? void 0 : row.market) || cv.market;
    return _applyMarketDefaults(__spreadProps(__spreadValues({}, cv), {
      targetCountry: country,
      country: (row == null ? void 0 : row.ar) || cv.country
    }), market);
  }
  function hasNumber(s) {
    return /\d/.test(s);
  }
  function _atsRisk(cv) {
    var reasons = [];
    if (cv.template === "modern" || cv.template === "gold") {
      reasons.push("columns");
    }
    if (cv.showPhoto && (cv.market === "ats" || cv.market === "jadarat")) {
      reasons.push("photo");
    }
    if (!cv.headline.trim()) reasons.push("headline");
    if (cv.experiences.some(function (e) {
      return (e.title || e.company) && !e.start;
    })) reasons.push("dates");
    var level = "low";
    if (reasons.length >= 2) level = "high";else if (reasons.length === 1) level = "moderate";
    if (cv.template === "modern") level = "high";
    return {
      level: level,
      reasons: reasons
    };
  }
  function _jobKeywordCoverage(cv) {
    var posting = cv.jobPosting.trim();
    if (posting.length < 20) return {
      keys: [],
      hit: [],
      missing: [],
      ratio: 0,
      strong: [],
      partial: []
    };
    var skillHay = "".concat(cv.headline, " ").concat(cv.skills, " ").concat((cv.skillsList || []).map(function (s) {
      return s.name;
    }).join(" ")).toLowerCase();
    var partialHay = "".concat(cv.summary, " ").concat(cv.experiences.map(function (e) {
      return "".concat(e.title, " ").concat(e.bullets);
    }).join(" "), " ").concat(cv.courses.map(function (c) {
      return c.name;
    }).join(" "), " ").concat(cv.projects.map(function (p) {
      return "".concat(p.name, " ").concat(p.detail);
    }).join(" ")).toLowerCase();
    var hay = "".concat(skillHay, " ").concat(partialHay);
    var stop = /* @__PURE__ */new Set(["this", "that", "with", "from", "your", "their", "have", "will", "the", "and", "for", "you", "\u0639\u0644\u0649", "\u0641\u064A", "\u0645\u0646", "\u0625\u0644\u0649", "\u0647\u0630\u0627", "\u0647\u0630\u0647", "\u0627\u0644\u062A\u064A", "\u0627\u0644\u0630\u064A", "\u0623\u0646", "\u0625\u0646", "\u0643\u0627\u0646", "\u064A\u0643\u0648\u0646"]);
    var keys = posting.toLowerCase().split(/(?:[\0-"\$-\*,-\/:-@\[-`\{-\xA9\xAB-\xB1\xB4\xB6-\xB8\xBB\xBF\xD7\xF7\u02C2-\u02C5\u02D2-\u02DF\u02E5-\u02EB\u02ED\u02EF-\u036F\u0375\u0378\u0379\u037E\u0380-\u0385\u0387\u038B\u038D\u03A2\u03F6\u0482-\u0489\u0530\u0557\u055A-\u055F\u0589\u058A\u058D-\u05CF\u05EB-\u05EE\u05F3-\u061F\u064B-\u065F\u066A-\u066D\u0670\u06D4\u06D6-\u06E4\u06E7-\u06ED\u06FD\u06FE\u0700-\u070F\u0711\u0730-\u074C\u07A6-\u07B0\u07B2-\u07BF\u07EB-\u07F3\u07F6-\u07F9\u07FB-\u07FF\u0816-\u0819\u081B-\u0823\u0825-\u0827\u0829-\u083F\u0859-\u085F\u086B-\u086F\u0888\u0890-\u089F\u08CA-\u0903\u093A-\u093C\u093E-\u094F\u0951-\u0957\u0962-\u0965\u0970\u0981-\u0984\u098D\u098E\u0991\u0992\u09A9\u09B1\u09B3-\u09B5\u09BA-\u09BC\u09BE-\u09CD\u09CF-\u09DB\u09DE\u09E2-\u09E5\u09F2\u09F3\u09FA\u09FB\u09FD-\u0A04\u0A0B-\u0A0E\u0A11\u0A12\u0A29\u0A31\u0A34\u0A37\u0A3A-\u0A58\u0A5D\u0A5F-\u0A65\u0A70\u0A71\u0A75-\u0A84\u0A8E\u0A92\u0AA9\u0AB1\u0AB4\u0ABA-\u0ABC\u0ABE-\u0ACF\u0AD1-\u0ADF\u0AE2-\u0AE5\u0AF0-\u0AF8\u0AFA-\u0B04\u0B0D\u0B0E\u0B11\u0B12\u0B29\u0B31\u0B34\u0B3A-\u0B3C\u0B3E-\u0B5B\u0B5E\u0B62-\u0B65\u0B70\u0B78-\u0B82\u0B84\u0B8B-\u0B8D\u0B91\u0B96-\u0B98\u0B9B\u0B9D\u0BA0-\u0BA2\u0BA5-\u0BA7\u0BAB-\u0BAD\u0BBA-\u0BCF\u0BD1-\u0BE5\u0BF3-\u0C04\u0C0D\u0C11\u0C29\u0C3A-\u0C3C\u0C3E-\u0C57\u0C5B\u0C5E\u0C5F\u0C62-\u0C65\u0C70-\u0C77\u0C7F\u0C81-\u0C84\u0C8D\u0C91\u0CA9\u0CB4\u0CBA-\u0CBC\u0CBE-\u0CDB\u0CDF\u0CE2-\u0CE5\u0CF0\u0CF3-\u0D03\u0D0D\u0D11\u0D3B\u0D3C\u0D3E-\u0D4D\u0D4F-\u0D53\u0D57\u0D62-\u0D65\u0D79\u0D80-\u0D84\u0D97-\u0D99\u0DB2\u0DBC\u0DBE\u0DBF\u0DC7-\u0DE5\u0DF0-\u0E00\u0E31\u0E34-\u0E3F\u0E47-\u0E4F\u0E5A-\u0E80\u0E83\u0E85\u0E8B\u0EA4\u0EA6\u0EB1\u0EB4-\u0EBC\u0EBE\u0EBF\u0EC5\u0EC7-\u0ECF\u0EDA\u0EDB\u0EE0-\u0EFF\u0F01-\u0F1F\u0F34-\u0F3F\u0F48\u0F6D-\u0F87\u0F8D-\u0FFF\u102B-\u103E\u104A-\u104F\u1056-\u1059\u105E-\u1060\u1062-\u1064\u1067-\u106D\u1071-\u1074\u1082-\u108D\u108F\u109A-\u109F\u10C6\u10C8-\u10CC\u10CE\u10CF\u10FB\u1249\u124E\u124F\u1257\u1259\u125E\u125F\u1289\u128E\u128F\u12B1\u12B6\u12B7\u12BF\u12C1\u12C6\u12C7\u12D7\u1311\u1316\u1317\u135B-\u1368\u137D-\u137F\u1390-\u139F\u13F6\u13F7\u13FE-\u1400\u166D\u166E\u1680\u169B-\u169F\u16EB-\u16ED\u16F9-\u16FF\u1712-\u171E\u1732-\u173F\u1752-\u175F\u176D\u1771-\u177F\u17B4-\u17D6\u17D8-\u17DB\u17DD-\u17DF\u17EA-\u17EF\u17FA-\u180F\u181A-\u181F\u1879-\u187F\u1885\u1886\u18A9\u18AB-\u18AF\u18F6-\u18FF\u191F-\u1945\u196E\u196F\u1975-\u197F\u19AC-\u19AF\u19CA-\u19CF\u19DB-\u19FF\u1A17-\u1A1F\u1A55-\u1A7F\u1A8A-\u1A8F\u1A9A-\u1AA6\u1AA8-\u1B04\u1B34-\u1B44\u1B4D-\u1B4F\u1B5A-\u1B82\u1BA1-\u1BAD\u1BE6-\u1BFF\u1C24-\u1C3F\u1C4A-\u1C4C\u1C7E\u1C7F\u1C8B-\u1C8F\u1CBB\u1CBC\u1CC0-\u1CE8\u1CED\u1CF4\u1CF7-\u1CF9\u1CFB-\u1CFF\u1DC0-\u1DFF\u1F16\u1F17\u1F1E\u1F1F\u1F46\u1F47\u1F4E\u1F4F\u1F58\u1F5A\u1F5C\u1F5E\u1F7E\u1F7F\u1FB5\u1FBD\u1FBF-\u1FC1\u1FC5\u1FCD-\u1FCF\u1FD4\u1FD5\u1FDC-\u1FDF\u1FED-\u1FF1\u1FF5\u1FFD-\u206F\u2072\u2073\u207A-\u207E\u208A-\u208E\u20A0-\u2101\u2103-\u2106\u2108\u2109\u2114\u2116-\u2118\u211E-\u2123\u2125\u2127\u2129\u212E\u213A\u213B\u2140-\u2144\u214A-\u214D\u214F\u218A-\u245F\u249C-\u24E9\u2500-\u2775\u2794-\u2BFF\u2CE5-\u2CEA\u2CEF-\u2CF1\u2CF4-\u2CFC\u2CFE\u2CFF\u2D26\u2D28-\u2D2C\u2D2E\u2D2F\u2D68-\u2D6E\u2D70-\u2D7F\u2D97-\u2D9F\u2DA7\u2DAF\u2DB7\u2DBF\u2DC7\u2DCF\u2DD7\u2DDF-\u2E2E\u2E30-\u3004\u3008-\u3020\u302A-\u3030\u3036\u3037\u303D-\u3040\u3097-\u309C\u30A0\u30FB\u3100-\u3104\u3130\u318F-\u3191\u3196-\u319F\u31C0-\u31EF\u3200-\u321F\u322A-\u3247\u3250\u3260-\u327F\u328A-\u32B0\u32C0-\u33FF\u4DC0-\u4DFF\uA48D-\uA4CF\uA4FE\uA4FF\uA60D-\uA60F\uA62C-\uA63F\uA66F-\uA67E\uA69E\uA69F\uA6F0-\uA716\uA720\uA721\uA789\uA78A\uA7DE-\uA7E1\uA7E3-\uA7F0\uA802\uA806\uA80B\uA823-\uA82F\uA836-\uA83F\uA874-\uA881\uA8B4-\uA8CF\uA8DA-\uA8F1\uA8F8-\uA8FA\uA8FC\uA8FF\uA926-\uA92F\uA947-\uA95F\uA97D-\uA983\uA9B3-\uA9CE\uA9DA-\uA9DF\uA9E5\uA9FF\uAA29-\uAA3F\uAA43\uAA4C-\uAA4F\uAA5A-\uAA5F\uAA77-\uAA79\uAA7B-\uAA7D\uAAB0\uAAB2-\uAAB4\uAAB7\uAAB8\uAABE\uAABF\uAAC1\uAAC3-\uAADA\uAADE\uAADF\uAAEB-\uAAF1\uAAF5-\uAB00\uAB07\uAB08\uAB0F\uAB10\uAB17-\uAB1F\uAB27\uAB2F\uAB5B\uAB6A\uAB6B\uAB6E\uAB6F\uABE3-\uABEF\uABFA-\uABFF\uD7A4-\uD7AF\uD7C7-\uD7CA\uD7FC-\uD7FF\uE000-\uF8FF\uFA6E\uFA6F\uFADA-\uFAFF\uFB07-\uFB12\uFB18-\uFB1C\uFB1E\uFB29\uFB37\uFB3D\uFB3F\uFB42\uFB45\uFBB2-\uFBD2\uFD3E-\uFD4F\uFD90\uFD91\uFDC8-\uFDEF\uFDFC-\uFE6F\uFE75\uFEFD-\uFF0F\uFF1A-\uFF20\uFF3B-\uFF40\uFF5B-\uFF65\uFFBF-\uFFC1\uFFC8\uFFC9\uFFD0\uFFD1\uFFD8\uFFD9\uFFDD-\uFFFF]|\uD800[\uDC0C\uDC27\uDC3B\uDC3E\uDC4E\uDC4F\uDC5E-\uDC7F\uDCFB-\uDD06\uDD34-\uDD3F\uDD79-\uDD89\uDD8C-\uDE7F\uDE9D-\uDE9F\uDED1-\uDEE0\uDEFC-\uDEFF\uDF24-\uDF2C\uDF4B-\uDF4F\uDF76-\uDF7F\uDF9E\uDF9F\uDFC4-\uDFC7\uDFD0\uDFD6-\uDFFF]|\uD801[\uDC9E\uDC9F\uDCAA-\uDCAF\uDCD4-\uDCD7\uDCFC-\uDCFF\uDD28-\uDD2F\uDD64-\uDD6F\uDD7B\uDD8B\uDD93\uDD96\uDDA2\uDDB2\uDDBA\uDDBD-\uDDBF\uDDF4-\uDDFF\uDF37-\uDF3F\uDF56-\uDF5F\uDF68-\uDF7F\uDF86\uDFB1\uDFC0-\uDFFF]|\uD802[\uDC06\uDC07\uDC09\uDC36\uDC39-\uDC3B\uDC3D\uDC3E\uDC56\uDC57\uDC77\uDC78\uDC9F-\uDCA6\uDCB0-\uDCDF\uDCF3\uDCF6-\uDCFA\uDD1C-\uDD1F\uDD3A-\uDD3F\uDD5A-\uDD7F\uDDB8-\uDDBB\uDDD0\uDDD1\uDE01-\uDE0F\uDE14\uDE18\uDE36-\uDE3F\uDE49-\uDE5F\uDE7F\uDEA0-\uDEBF\uDEC8\uDEE5-\uDEEA\uDEF0-\uDEFF\uDF36-\uDF3F\uDF56\uDF57\uDF73-\uDF77\uDF92-\uDFA8\uDFB0-\uDFFF]|\uD803[\uDC49-\uDC7F\uDCB3-\uDCBF\uDCF3-\uDCF9\uDD24-\uDD2F\uDD3A-\uDD3F\uDD66-\uDD6E\uDD86-\uDE5F\uDE7F\uDEAA-\uDEAF\uDEB2-\uDEC1\uDEC8-\uDED8\uDEEF-\uDEFF\uDF28-\uDF2F\uDF46-\uDF50\uDF55-\uDF6F\uDF82-\uDFAF\uDFCC-\uDFDF\uDFF7-\uDFFF]|\uD804[\uDC00-\uDC02\uDC38-\uDC51\uDC70\uDC73\uDC74\uDC76-\uDC82\uDCB0-\uDCCF\uDCE9-\uDCEF\uDCFA-\uDD02\uDD27-\uDD35\uDD40-\uDD43\uDD45\uDD46\uDD48-\uDD4F\uDD73-\uDD75\uDD77-\uDD82\uDDB3-\uDDC0\uDDC5-\uDDCF\uDDDB\uDDDD-\uDDE0\uDDF5-\uDDFF\uDE12\uDE2C-\uDE3E\uDE41-\uDE7F\uDE87\uDE89\uDE8E\uDE9E\uDEA9-\uDEAF\uDEDF-\uDEEF\uDEFA-\uDF04\uDF0D\uDF0E\uDF11\uDF12\uDF29\uDF31\uDF34\uDF3A-\uDF3C\uDF3E-\uDF4F\uDF51-\uDF5C\uDF62-\uDF7F\uDF8A\uDF8C\uDF8D\uDF8F\uDFB6\uDFB8-\uDFD0\uDFD2\uDFD4-\uDFFF]|\uD805[\uDC35-\uDC46\uDC4B-\uDC4F\uDC5A-\uDC5E\uDC62-\uDC7F\uDCB0-\uDCC3\uDCC6\uDCC8-\uDCCF\uDCDA-\uDD7F\uDDAF-\uDDD7\uDDDC-\uDDFF\uDE30-\uDE43\uDE45-\uDE4F\uDE5A-\uDE7F\uDEAB-\uDEB7\uDEB9-\uDEBF\uDECA-\uDECF\uDEE4-\uDEFF\uDF1B-\uDF2F\uDF3C-\uDF3F\uDF47-\uDFFF]|\uD806[\uDC2C-\uDC9F\uDCF3-\uDCFE\uDD07\uDD08\uDD0A\uDD0B\uDD14\uDD17\uDD30-\uDD3E\uDD40\uDD42-\uDD4F\uDD5A-\uDD9F\uDDA8\uDDA9\uDDD1-\uDDE0\uDDE2\uDDE4-\uDDFF\uDE01-\uDE0A\uDE33-\uDE39\uDE3B-\uDE4F\uDE51-\uDE5B\uDE8A-\uDE9C\uDE9E-\uDEAF\uDEF9-\uDF09\uDF0B-\uDFBF\uDFE1-\uDFEF\uDFFA-\uDFFF]|\uD807[\uDC09\uDC2F-\uDC3F\uDC41-\uDC4F\uDC6D-\uDC71\uDC90-\uDCFF\uDD07\uDD0A\uDD31-\uDD45\uDD47-\uDD4F\uDD5A-\uDD5F\uDD66\uDD69\uDD8A-\uDD97\uDD99-\uDD9F\uDDAA-\uDDAF\uDDDC-\uDDDF\uDDEA-\uDDF0\uDDF2-\uDEDF\uDEF3-\uDF01\uDF03\uDF11\uDF34-\uDF4F\uDF5A-\uDFAF\uDFB1-\uDFBF\uDFD5-\uDFFF]|\uD808[\uDF9A-\uDFFF]|\uD809[\uDC70-\uDC74\uDD44-\uDD4F\uDE87-\uDFFF]|[\uD80A\uD812-\uD817\uD819\uD825-\uD82A\uD82D\uD82E\uD830-\uD832\uD836\uD83D\uD83F\uD87C\uD87D\uD87F\uD88E-\uD8B3\uD8C0-\uDBFF][\uDC00-\uDFFF]|\uD80B[\uDC00-\uDF8F\uDFF1-\uDFFF]|\uD80D[\uDC30-\uDC40\uDC47-\uDC5F]|\uD810[\uDFFB-\uDFFF]|\uD811[\uDE47-\uDFFF]|\uD818[\uDC00-\uDCFF\uDD1E-\uDD2F\uDD3A-\uDFFF]|\uD81A[\uDE39-\uDE3F\uDE5F\uDE6A-\uDE6F\uDEBF\uDECA-\uDECF\uDEEE-\uDEFF\uDF30-\uDF3F\uDF44-\uDF4F\uDF5A\uDF62\uDF78-\uDF7C\uDF90-\uDFFF]|\uD81B[\uDC00-\uDD3F\uDD6D-\uDD6F\uDD7A-\uDE3F\uDE97-\uDE9F\uDEB9\uDEBA\uDED4-\uDEFF\uDF4B-\uDF4F\uDF51-\uDF92\uDFA0-\uDFDF\uDFE2\uDFE4-\uDFF1\uDFF7-\uDFFF]|\uD823[\uDCDB-\uDCFE\uDD21-\uDD7F\uDDF3-\uDDFF]|\uD824[\uDD92-\uDD9F\uDDD3-\uDFFF]|\uD82B[\uDC00-\uDFEF\uDFF4\uDFFC\uDFFF]|\uD82C[\uDD29-\uDD31\uDD33-\uDD4F\uDD53\uDD54\uDD56-\uDD63\uDD69-\uDD6F\uDEFC-\uDFFF]|\uD82F[\uDC6B-\uDC6F\uDC7D-\uDC7F\uDC89-\uDC8F\uDC9A-\uDFFF]|\uD833[\uDC00-\uDCEF\uDCFA-\uDFFF]|\uD834[\uDC00-\uDEBF\uDED4-\uDEDF\uDEF4-\uDF5F\uDF79-\uDFFF]|\uD835[\uDC55\uDC9D\uDCA0\uDCA1\uDCA3\uDCA4\uDCA7\uDCA8\uDCAD\uDCBA\uDCBC\uDCC4\uDD06\uDD0B\uDD0C\uDD15\uDD1D\uDD3A\uDD3F\uDD45\uDD47-\uDD49\uDD51\uDEA7\uDEC1\uDEDB\uDEFB\uDF15\uDF35\uDF4F\uDF6F\uDF89\uDFA9\uDFC3\uDFCC\uDFCD]|\uD837[\uDC00-\uDEFF\uDF82-\uDF8F\uDF97-\uDFCC]|\uD838[\uDC00-\uDC2F\uDC6E-\uDCFF\uDD2D-\uDD36\uDD3E\uDD3F\uDD4A-\uDD4D\uDD4F-\uDE8F\uDEAE-\uDEBF\uDEEC-\uDEEF\uDEFA-\uDFFF]|\uD839[\uDC00-\uDCCF\uDCEC-\uDCEF\uDCFA-\uDDCF\uDDEE\uDDEF\uDDFB-\uDEBF\uDEDF\uDEE3\uDEE6\uDEEE\uDEEF\uDEF5-\uDEFD\uDF00-\uDFDF\uDFE7\uDFEC\uDFEF\uDFFF]|\uD83A[\uDCC5\uDCC6\uDCD0-\uDCFF\uDD44-\uDD4A\uDD4C-\uDD4F\uDD5A-\uDFFF]|\uD83B[\uDC00-\uDC70\uDCAC\uDCB0\uDCB5-\uDD00\uDD2E\uDD3E-\uDDFF\uDE04\uDE20\uDE23\uDE25\uDE26\uDE28\uDE33\uDE38\uDE3A\uDE3C-\uDE41\uDE43-\uDE46\uDE48\uDE4A\uDE4C\uDE50\uDE53\uDE55\uDE56\uDE58\uDE5A\uDE5C\uDE5E\uDE60\uDE63\uDE65\uDE66\uDE6B\uDE73\uDE78\uDE7D\uDE7F\uDE8A\uDE9C-\uDEA0\uDEA4\uDEAA\uDEBC-\uDFFF]|\uD83C[\uDC00-\uDCFF\uDD0D-\uDFFF]|\uD83E[\uDC00-\uDFEF\uDFFA-\uDFFF]|\uD869[\uDEE0-\uDEFF]|\uD86E\uDC1F|\uD873[\uDEAE\uDEAF]|\uD87A[\uDFE1-\uDFEF]|\uD87B[\uDE5E-\uDFFF]|\uD87E[\uDE1E-\uDFFF]|\uD884[\uDF4B-\uDF4F]|\uD88D[\uDC7A-\uDFFF]|\uD8BF[\uDC40-\uDFFF]|[\uD800-\uDBFF](?![\uDC00-\uDFFF])|(?:[^\uD800-\uDBFF]|^)[\uDC00-\uDFFF])+/).filter(function (w) {
      return w.length > 3 && !stop.has(w);
    });
    var uniq = [];
    var _iterator4 = _createForOfIteratorHelper(keys),
      _step4;
    try {
      for (_iterator4.s(); !(_step4 = _iterator4.n()).done;) {
        var k = _step4.value;
        if (!uniq.includes(k)) uniq.push(k);
        if (uniq.length >= 28) break;
      }
    } catch (err) {
      _iterator4.e(err);
    } finally {
      _iterator4.f();
    }
    var strong = uniq.filter(function (k) {
      return skillHay.includes(k);
    });
    var partial = uniq.filter(function (k) {
      return !skillHay.includes(k) && partialHay.includes(k);
    });
    var hit = uniq.filter(function (k) {
      return hay.includes(k);
    });
    var missing = uniq.filter(function (k) {
      return !hay.includes(k);
    });
    return {
      keys: uniq,
      hit: hit,
      missing: missing,
      strong: strong,
      partial: partial,
      ratio: uniq.length ? hit.length / uniq.length : 0
    };
  }
  function _jobAlignment(cv) {
    var empty = {
      qualifications: {
        strong: [],
        partial: [],
        missing: []
      },
      experience: {
        relevant: [],
        partial: [],
        none: []
      }
    };
    var posting = cv.jobPosting.trim();
    if (posting.length < 20) return empty;
    var kw = _jobKeywordCoverage(cv);
    var eduHay = cv.education.map(function (e) {
      return "".concat(_DEGREE_LABELS[e.degreeLevel].ar, " ").concat(_DEGREE_LABELS[e.degreeLevel].en, " ").concat(e.field, " ").concat(e.school);
    }).join(" ").toLowerCase();
    var certHay = cv.certificates.map(function (c) {
      return "".concat(c.name, " ").concat(c.issuer);
    }).join(" ").toLowerCase();
    var courseHay = cv.courses.map(function (c) {
      return "".concat(c.name, " ").concat(c.gained);
    }).join(" ").toLowerCase();
    var qualHay = "".concat(eduHay, " ").concat(certHay);
    var credentialish = /bachelor|master|phd|degree|certif|license|licence|pmp|aws|cfa|cisco|ielts|toefl|شهادة|بكالوريوس|ماجستير|دكتوراه|رخصة|مؤهل|دبلوم/i;
    var strong = kw.keys.filter(function (k) {
      return qualHay.includes(k);
    });
    var partial = kw.keys.filter(function (k) {
      return !qualHay.includes(k) && courseHay.includes(k);
    });
    var missing = kw.missing.filter(function (k) {
      return credentialish.test(k) || k.length > 6;
    }).slice(0, 8);
    var targetHay = "".concat(cv.targetRole, " ").concat(cv.headline, " ").concat(posting.slice(0, 280)).toLowerCase();
    var targetTokens = targetHay.split(/(?:[\0-"\$-\*,-\/:-@\[-`\{-\xA9\xAB-\xB1\xB4\xB6-\xB8\xBB\xBF\xD7\xF7\u02C2-\u02C5\u02D2-\u02DF\u02E5-\u02EB\u02ED\u02EF-\u036F\u0375\u0378\u0379\u037E\u0380-\u0385\u0387\u038B\u038D\u03A2\u03F6\u0482-\u0489\u0530\u0557\u055A-\u055F\u0589\u058A\u058D-\u05CF\u05EB-\u05EE\u05F3-\u061F\u064B-\u065F\u066A-\u066D\u0670\u06D4\u06D6-\u06E4\u06E7-\u06ED\u06FD\u06FE\u0700-\u070F\u0711\u0730-\u074C\u07A6-\u07B0\u07B2-\u07BF\u07EB-\u07F3\u07F6-\u07F9\u07FB-\u07FF\u0816-\u0819\u081B-\u0823\u0825-\u0827\u0829-\u083F\u0859-\u085F\u086B-\u086F\u0888\u0890-\u089F\u08CA-\u0903\u093A-\u093C\u093E-\u094F\u0951-\u0957\u0962-\u0965\u0970\u0981-\u0984\u098D\u098E\u0991\u0992\u09A9\u09B1\u09B3-\u09B5\u09BA-\u09BC\u09BE-\u09CD\u09CF-\u09DB\u09DE\u09E2-\u09E5\u09F2\u09F3\u09FA\u09FB\u09FD-\u0A04\u0A0B-\u0A0E\u0A11\u0A12\u0A29\u0A31\u0A34\u0A37\u0A3A-\u0A58\u0A5D\u0A5F-\u0A65\u0A70\u0A71\u0A75-\u0A84\u0A8E\u0A92\u0AA9\u0AB1\u0AB4\u0ABA-\u0ABC\u0ABE-\u0ACF\u0AD1-\u0ADF\u0AE2-\u0AE5\u0AF0-\u0AF8\u0AFA-\u0B04\u0B0D\u0B0E\u0B11\u0B12\u0B29\u0B31\u0B34\u0B3A-\u0B3C\u0B3E-\u0B5B\u0B5E\u0B62-\u0B65\u0B70\u0B78-\u0B82\u0B84\u0B8B-\u0B8D\u0B91\u0B96-\u0B98\u0B9B\u0B9D\u0BA0-\u0BA2\u0BA5-\u0BA7\u0BAB-\u0BAD\u0BBA-\u0BCF\u0BD1-\u0BE5\u0BF3-\u0C04\u0C0D\u0C11\u0C29\u0C3A-\u0C3C\u0C3E-\u0C57\u0C5B\u0C5E\u0C5F\u0C62-\u0C65\u0C70-\u0C77\u0C7F\u0C81-\u0C84\u0C8D\u0C91\u0CA9\u0CB4\u0CBA-\u0CBC\u0CBE-\u0CDB\u0CDF\u0CE2-\u0CE5\u0CF0\u0CF3-\u0D03\u0D0D\u0D11\u0D3B\u0D3C\u0D3E-\u0D4D\u0D4F-\u0D53\u0D57\u0D62-\u0D65\u0D79\u0D80-\u0D84\u0D97-\u0D99\u0DB2\u0DBC\u0DBE\u0DBF\u0DC7-\u0DE5\u0DF0-\u0E00\u0E31\u0E34-\u0E3F\u0E47-\u0E4F\u0E5A-\u0E80\u0E83\u0E85\u0E8B\u0EA4\u0EA6\u0EB1\u0EB4-\u0EBC\u0EBE\u0EBF\u0EC5\u0EC7-\u0ECF\u0EDA\u0EDB\u0EE0-\u0EFF\u0F01-\u0F1F\u0F34-\u0F3F\u0F48\u0F6D-\u0F87\u0F8D-\u0FFF\u102B-\u103E\u104A-\u104F\u1056-\u1059\u105E-\u1060\u1062-\u1064\u1067-\u106D\u1071-\u1074\u1082-\u108D\u108F\u109A-\u109F\u10C6\u10C8-\u10CC\u10CE\u10CF\u10FB\u1249\u124E\u124F\u1257\u1259\u125E\u125F\u1289\u128E\u128F\u12B1\u12B6\u12B7\u12BF\u12C1\u12C6\u12C7\u12D7\u1311\u1316\u1317\u135B-\u1368\u137D-\u137F\u1390-\u139F\u13F6\u13F7\u13FE-\u1400\u166D\u166E\u1680\u169B-\u169F\u16EB-\u16ED\u16F9-\u16FF\u1712-\u171E\u1732-\u173F\u1752-\u175F\u176D\u1771-\u177F\u17B4-\u17D6\u17D8-\u17DB\u17DD-\u17DF\u17EA-\u17EF\u17FA-\u180F\u181A-\u181F\u1879-\u187F\u1885\u1886\u18A9\u18AB-\u18AF\u18F6-\u18FF\u191F-\u1945\u196E\u196F\u1975-\u197F\u19AC-\u19AF\u19CA-\u19CF\u19DB-\u19FF\u1A17-\u1A1F\u1A55-\u1A7F\u1A8A-\u1A8F\u1A9A-\u1AA6\u1AA8-\u1B04\u1B34-\u1B44\u1B4D-\u1B4F\u1B5A-\u1B82\u1BA1-\u1BAD\u1BE6-\u1BFF\u1C24-\u1C3F\u1C4A-\u1C4C\u1C7E\u1C7F\u1C8B-\u1C8F\u1CBB\u1CBC\u1CC0-\u1CE8\u1CED\u1CF4\u1CF7-\u1CF9\u1CFB-\u1CFF\u1DC0-\u1DFF\u1F16\u1F17\u1F1E\u1F1F\u1F46\u1F47\u1F4E\u1F4F\u1F58\u1F5A\u1F5C\u1F5E\u1F7E\u1F7F\u1FB5\u1FBD\u1FBF-\u1FC1\u1FC5\u1FCD-\u1FCF\u1FD4\u1FD5\u1FDC-\u1FDF\u1FED-\u1FF1\u1FF5\u1FFD-\u206F\u2072\u2073\u207A-\u207E\u208A-\u208E\u20A0-\u2101\u2103-\u2106\u2108\u2109\u2114\u2116-\u2118\u211E-\u2123\u2125\u2127\u2129\u212E\u213A\u213B\u2140-\u2144\u214A-\u214D\u214F\u218A-\u245F\u249C-\u24E9\u2500-\u2775\u2794-\u2BFF\u2CE5-\u2CEA\u2CEF-\u2CF1\u2CF4-\u2CFC\u2CFE\u2CFF\u2D26\u2D28-\u2D2C\u2D2E\u2D2F\u2D68-\u2D6E\u2D70-\u2D7F\u2D97-\u2D9F\u2DA7\u2DAF\u2DB7\u2DBF\u2DC7\u2DCF\u2DD7\u2DDF-\u2E2E\u2E30-\u3004\u3008-\u3020\u302A-\u3030\u3036\u3037\u303D-\u3040\u3097-\u309C\u30A0\u30FB\u3100-\u3104\u3130\u318F-\u3191\u3196-\u319F\u31C0-\u31EF\u3200-\u321F\u322A-\u3247\u3250\u3260-\u327F\u328A-\u32B0\u32C0-\u33FF\u4DC0-\u4DFF\uA48D-\uA4CF\uA4FE\uA4FF\uA60D-\uA60F\uA62C-\uA63F\uA66F-\uA67E\uA69E\uA69F\uA6F0-\uA716\uA720\uA721\uA789\uA78A\uA7DE-\uA7E1\uA7E3-\uA7F0\uA802\uA806\uA80B\uA823-\uA82F\uA836-\uA83F\uA874-\uA881\uA8B4-\uA8CF\uA8DA-\uA8F1\uA8F8-\uA8FA\uA8FC\uA8FF\uA926-\uA92F\uA947-\uA95F\uA97D-\uA983\uA9B3-\uA9CE\uA9DA-\uA9DF\uA9E5\uA9FF\uAA29-\uAA3F\uAA43\uAA4C-\uAA4F\uAA5A-\uAA5F\uAA77-\uAA79\uAA7B-\uAA7D\uAAB0\uAAB2-\uAAB4\uAAB7\uAAB8\uAABE\uAABF\uAAC1\uAAC3-\uAADA\uAADE\uAADF\uAAEB-\uAAF1\uAAF5-\uAB00\uAB07\uAB08\uAB0F\uAB10\uAB17-\uAB1F\uAB27\uAB2F\uAB5B\uAB6A\uAB6B\uAB6E\uAB6F\uABE3-\uABEF\uABFA-\uABFF\uD7A4-\uD7AF\uD7C7-\uD7CA\uD7FC-\uD7FF\uE000-\uF8FF\uFA6E\uFA6F\uFADA-\uFAFF\uFB07-\uFB12\uFB18-\uFB1C\uFB1E\uFB29\uFB37\uFB3D\uFB3F\uFB42\uFB45\uFBB2-\uFBD2\uFD3E-\uFD4F\uFD90\uFD91\uFDC8-\uFDEF\uFDFC-\uFE6F\uFE75\uFEFD-\uFF0F\uFF1A-\uFF20\uFF3B-\uFF40\uFF5B-\uFF65\uFFBF-\uFFC1\uFFC8\uFFC9\uFFD0\uFFD1\uFFD8\uFFD9\uFFDD-\uFFFF]|\uD800[\uDC0C\uDC27\uDC3B\uDC3E\uDC4E\uDC4F\uDC5E-\uDC7F\uDCFB-\uDD06\uDD34-\uDD3F\uDD79-\uDD89\uDD8C-\uDE7F\uDE9D-\uDE9F\uDED1-\uDEE0\uDEFC-\uDEFF\uDF24-\uDF2C\uDF4B-\uDF4F\uDF76-\uDF7F\uDF9E\uDF9F\uDFC4-\uDFC7\uDFD0\uDFD6-\uDFFF]|\uD801[\uDC9E\uDC9F\uDCAA-\uDCAF\uDCD4-\uDCD7\uDCFC-\uDCFF\uDD28-\uDD2F\uDD64-\uDD6F\uDD7B\uDD8B\uDD93\uDD96\uDDA2\uDDB2\uDDBA\uDDBD-\uDDBF\uDDF4-\uDDFF\uDF37-\uDF3F\uDF56-\uDF5F\uDF68-\uDF7F\uDF86\uDFB1\uDFC0-\uDFFF]|\uD802[\uDC06\uDC07\uDC09\uDC36\uDC39-\uDC3B\uDC3D\uDC3E\uDC56\uDC57\uDC77\uDC78\uDC9F-\uDCA6\uDCB0-\uDCDF\uDCF3\uDCF6-\uDCFA\uDD1C-\uDD1F\uDD3A-\uDD3F\uDD5A-\uDD7F\uDDB8-\uDDBB\uDDD0\uDDD1\uDE01-\uDE0F\uDE14\uDE18\uDE36-\uDE3F\uDE49-\uDE5F\uDE7F\uDEA0-\uDEBF\uDEC8\uDEE5-\uDEEA\uDEF0-\uDEFF\uDF36-\uDF3F\uDF56\uDF57\uDF73-\uDF77\uDF92-\uDFA8\uDFB0-\uDFFF]|\uD803[\uDC49-\uDC7F\uDCB3-\uDCBF\uDCF3-\uDCF9\uDD24-\uDD2F\uDD3A-\uDD3F\uDD66-\uDD6E\uDD86-\uDE5F\uDE7F\uDEAA-\uDEAF\uDEB2-\uDEC1\uDEC8-\uDED8\uDEEF-\uDEFF\uDF28-\uDF2F\uDF46-\uDF50\uDF55-\uDF6F\uDF82-\uDFAF\uDFCC-\uDFDF\uDFF7-\uDFFF]|\uD804[\uDC00-\uDC02\uDC38-\uDC51\uDC70\uDC73\uDC74\uDC76-\uDC82\uDCB0-\uDCCF\uDCE9-\uDCEF\uDCFA-\uDD02\uDD27-\uDD35\uDD40-\uDD43\uDD45\uDD46\uDD48-\uDD4F\uDD73-\uDD75\uDD77-\uDD82\uDDB3-\uDDC0\uDDC5-\uDDCF\uDDDB\uDDDD-\uDDE0\uDDF5-\uDDFF\uDE12\uDE2C-\uDE3E\uDE41-\uDE7F\uDE87\uDE89\uDE8E\uDE9E\uDEA9-\uDEAF\uDEDF-\uDEEF\uDEFA-\uDF04\uDF0D\uDF0E\uDF11\uDF12\uDF29\uDF31\uDF34\uDF3A-\uDF3C\uDF3E-\uDF4F\uDF51-\uDF5C\uDF62-\uDF7F\uDF8A\uDF8C\uDF8D\uDF8F\uDFB6\uDFB8-\uDFD0\uDFD2\uDFD4-\uDFFF]|\uD805[\uDC35-\uDC46\uDC4B-\uDC4F\uDC5A-\uDC5E\uDC62-\uDC7F\uDCB0-\uDCC3\uDCC6\uDCC8-\uDCCF\uDCDA-\uDD7F\uDDAF-\uDDD7\uDDDC-\uDDFF\uDE30-\uDE43\uDE45-\uDE4F\uDE5A-\uDE7F\uDEAB-\uDEB7\uDEB9-\uDEBF\uDECA-\uDECF\uDEE4-\uDEFF\uDF1B-\uDF2F\uDF3C-\uDF3F\uDF47-\uDFFF]|\uD806[\uDC2C-\uDC9F\uDCF3-\uDCFE\uDD07\uDD08\uDD0A\uDD0B\uDD14\uDD17\uDD30-\uDD3E\uDD40\uDD42-\uDD4F\uDD5A-\uDD9F\uDDA8\uDDA9\uDDD1-\uDDE0\uDDE2\uDDE4-\uDDFF\uDE01-\uDE0A\uDE33-\uDE39\uDE3B-\uDE4F\uDE51-\uDE5B\uDE8A-\uDE9C\uDE9E-\uDEAF\uDEF9-\uDF09\uDF0B-\uDFBF\uDFE1-\uDFEF\uDFFA-\uDFFF]|\uD807[\uDC09\uDC2F-\uDC3F\uDC41-\uDC4F\uDC6D-\uDC71\uDC90-\uDCFF\uDD07\uDD0A\uDD31-\uDD45\uDD47-\uDD4F\uDD5A-\uDD5F\uDD66\uDD69\uDD8A-\uDD97\uDD99-\uDD9F\uDDAA-\uDDAF\uDDDC-\uDDDF\uDDEA-\uDDF0\uDDF2-\uDEDF\uDEF3-\uDF01\uDF03\uDF11\uDF34-\uDF4F\uDF5A-\uDFAF\uDFB1-\uDFBF\uDFD5-\uDFFF]|\uD808[\uDF9A-\uDFFF]|\uD809[\uDC70-\uDC74\uDD44-\uDD4F\uDE87-\uDFFF]|[\uD80A\uD812-\uD817\uD819\uD825-\uD82A\uD82D\uD82E\uD830-\uD832\uD836\uD83D\uD83F\uD87C\uD87D\uD87F\uD88E-\uD8B3\uD8C0-\uDBFF][\uDC00-\uDFFF]|\uD80B[\uDC00-\uDF8F\uDFF1-\uDFFF]|\uD80D[\uDC30-\uDC40\uDC47-\uDC5F]|\uD810[\uDFFB-\uDFFF]|\uD811[\uDE47-\uDFFF]|\uD818[\uDC00-\uDCFF\uDD1E-\uDD2F\uDD3A-\uDFFF]|\uD81A[\uDE39-\uDE3F\uDE5F\uDE6A-\uDE6F\uDEBF\uDECA-\uDECF\uDEEE-\uDEFF\uDF30-\uDF3F\uDF44-\uDF4F\uDF5A\uDF62\uDF78-\uDF7C\uDF90-\uDFFF]|\uD81B[\uDC00-\uDD3F\uDD6D-\uDD6F\uDD7A-\uDE3F\uDE97-\uDE9F\uDEB9\uDEBA\uDED4-\uDEFF\uDF4B-\uDF4F\uDF51-\uDF92\uDFA0-\uDFDF\uDFE2\uDFE4-\uDFF1\uDFF7-\uDFFF]|\uD823[\uDCDB-\uDCFE\uDD21-\uDD7F\uDDF3-\uDDFF]|\uD824[\uDD92-\uDD9F\uDDD3-\uDFFF]|\uD82B[\uDC00-\uDFEF\uDFF4\uDFFC\uDFFF]|\uD82C[\uDD29-\uDD31\uDD33-\uDD4F\uDD53\uDD54\uDD56-\uDD63\uDD69-\uDD6F\uDEFC-\uDFFF]|\uD82F[\uDC6B-\uDC6F\uDC7D-\uDC7F\uDC89-\uDC8F\uDC9A-\uDFFF]|\uD833[\uDC00-\uDCEF\uDCFA-\uDFFF]|\uD834[\uDC00-\uDEBF\uDED4-\uDEDF\uDEF4-\uDF5F\uDF79-\uDFFF]|\uD835[\uDC55\uDC9D\uDCA0\uDCA1\uDCA3\uDCA4\uDCA7\uDCA8\uDCAD\uDCBA\uDCBC\uDCC4\uDD06\uDD0B\uDD0C\uDD15\uDD1D\uDD3A\uDD3F\uDD45\uDD47-\uDD49\uDD51\uDEA7\uDEC1\uDEDB\uDEFB\uDF15\uDF35\uDF4F\uDF6F\uDF89\uDFA9\uDFC3\uDFCC\uDFCD]|\uD837[\uDC00-\uDEFF\uDF82-\uDF8F\uDF97-\uDFCC]|\uD838[\uDC00-\uDC2F\uDC6E-\uDCFF\uDD2D-\uDD36\uDD3E\uDD3F\uDD4A-\uDD4D\uDD4F-\uDE8F\uDEAE-\uDEBF\uDEEC-\uDEEF\uDEFA-\uDFFF]|\uD839[\uDC00-\uDCCF\uDCEC-\uDCEF\uDCFA-\uDDCF\uDDEE\uDDEF\uDDFB-\uDEBF\uDEDF\uDEE3\uDEE6\uDEEE\uDEEF\uDEF5-\uDEFD\uDF00-\uDFDF\uDFE7\uDFEC\uDFEF\uDFFF]|\uD83A[\uDCC5\uDCC6\uDCD0-\uDCFF\uDD44-\uDD4A\uDD4C-\uDD4F\uDD5A-\uDFFF]|\uD83B[\uDC00-\uDC70\uDCAC\uDCB0\uDCB5-\uDD00\uDD2E\uDD3E-\uDDFF\uDE04\uDE20\uDE23\uDE25\uDE26\uDE28\uDE33\uDE38\uDE3A\uDE3C-\uDE41\uDE43-\uDE46\uDE48\uDE4A\uDE4C\uDE50\uDE53\uDE55\uDE56\uDE58\uDE5A\uDE5C\uDE5E\uDE60\uDE63\uDE65\uDE66\uDE6B\uDE73\uDE78\uDE7D\uDE7F\uDE8A\uDE9C-\uDEA0\uDEA4\uDEAA\uDEBC-\uDFFF]|\uD83C[\uDC00-\uDCFF\uDD0D-\uDFFF]|\uD83E[\uDC00-\uDFEF\uDFFA-\uDFFF]|\uD869[\uDEE0-\uDEFF]|\uD86E\uDC1F|\uD873[\uDEAE\uDEAF]|\uD87A[\uDFE1-\uDFEF]|\uD87B[\uDE5E-\uDFFF]|\uD87E[\uDE1E-\uDFFF]|\uD884[\uDF4B-\uDF4F]|\uD88D[\uDC7A-\uDFFF]|\uD8BF[\uDC40-\uDFFF]|[\uD800-\uDBFF](?![\uDC00-\uDFFF])|(?:[^\uD800-\uDBFF]|^)[\uDC00-\uDFFF])+/).filter(function (w) {
      return w.length > 3;
    });
    var experience = {
      relevant: [],
      partial: [],
      none: []
    };
    cv.experiences.filter(function (e) {
      return e.title.trim() || e.company.trim();
    }).forEach(function (e) {
      var label = [e.title, e.company].filter(function (x) {
        return x.trim();
      }).join(" \u2014 ");
      var titleHay = "".concat(e.title, " ").concat(e.company).toLowerCase();
      var bulletHay = e.bullets.toLowerCase();
      var titleHit = targetTokens.some(function (t) {
        return titleHay.includes(t);
      });
      var bulletHit = kw.keys.some(function (k) {
        return bulletHay.includes(k);
      });
      if (titleHit) experience.relevant.push(label);else if (bulletHit) experience.partial.push(label);else experience.none.push(label);
    });
    return {
      qualifications: {
        strong: strong,
        partial: partial,
        missing: missing
      },
      experience: experience
    };
  }
  function _gpaAdvice(gpa, scale) {
    var n = parseFloat(String(gpa).replace(",", "."));
    if (!Number.isFinite(n) || n <= 0) {
      return {
        suggestHide: false,
        line: "\u0623\u0638\u0647\u0631 \u0627\u0644\u0645\u0639\u062F\u0644 \u0625\u0646 \u0643\u0627\u0646 \u064A\u062F\u0639\u0645 \u0645\u0644\u0641\u0643 \u0644\u0647\u0630\u0647 \u0627\u0644\u0648\u0638\u064A\u0641\u0629\u061B \u0623\u062E\u0641\u0647 \u0625\u0646 \u0643\u0627\u0646 \u0636\u0639\u064A\u0641\u0627\u064B \u0646\u0633\u0628\u0629\u064B \u0644\u0633\u0648\u0642\u0643. \u0627\u0644\u0642\u0631\u0627\u0631 \u0644\u0643.",
        code: "unknown",
        n: "",
        scale: scale
      };
    }
    var ratio = scale === "4" ? n / 4 : scale === "5" ? n / 5 : n / 100;
    var shown = String(n);
    if (ratio < 0.62) {
      return {
        suggestHide: true,
        line: "\u0627\u0642\u062A\u0631\u0627\u062D \u0641\u0642\u0637: ".concat(n, "/").concat(scale, " \u0642\u062F \u0644\u0627 \u064A\u062F\u0639\u0645 \u0645\u0644\u0641\u0643 \u0641\u064A \u0633\u0648\u0642 \u062A\u0646\u0627\u0641\u0633\u064A \u2014 \u064A\u0645\u0643\u0646\u0643 \u0625\u062E\u0641\u0627\u0621\u0647. \u0644\u0646 \u0646\u064F\u062E\u0641\u064A\u0647 \u0646\u064A\u0627\u0628\u0629\u064B \u0639\u0646\u0643."),
        code: "low",
        n: shown,
        scale: scale
      };
    }
    if (ratio >= 0.8) {
      return {
        suggestHide: false,
        line: "".concat(n, "/").concat(scale, " \u0631\u0642\u0645 \u0648\u0627\u0636\u062D \u2014 \u0625\u0628\u0642\u0627\u0624\u0647 \u064A\u0633\u0627\u0639\u062F \u0625\u0646 \u0643\u0627\u0646 \u0627\u0644\u062F\u0648\u0631 \u0623\u0643\u0627\u062F\u064A\u0645\u064A\u0627\u064B \u0623\u0648 \u062D\u062F\u064A\u062B \u062A\u062E\u0631\u062C."),
        code: "strong",
        n: shown,
        scale: scale
      };
    }
    return {
      suggestHide: false,
      line: "\u0627\u0644\u0645\u0639\u062F\u0644 \u0641\u064A \u0627\u0644\u0646\u0637\u0627\u0642 \u0627\u0644\u0645\u062A\u0648\u0633\u0637. \u0623\u0638\u0647\u0631\u0647 \u0625\u0646 \u0637\u064F\u0644\u0628 \u0623\u0648 \u0625\u0646 \u0643\u0627\u0646 \u0633\u0648\u0642\u0643 \u064A\u0642\u0631\u0623\u0647\u060C \u0648\u0625\u0644\u0627 \u0623\u062E\u0641\u0647.",
      code: "mid",
      n: shown,
      scale: scale
    };
  }
  function _dateFlags(cv) {
    var tips = [];
    cv.experiences.forEach(function (e) {
      if (!e.title.trim() && !e.company.trim()) return;
      var label = e.title.trim() || e.company.trim();
      var s = parseYm(e.start);
      var en = parseYm(e.end);
      if (e.current && e.end.trim()) {
        tips.push({
          id: "date-current-".concat(e.id),
          level: "warn",
          title: "\u062A\u0627\u0631\u064A\u062E \u0646\u0647\u0627\u064A\u0629 \u0645\u0639 \xAB\u0645\u0627 \u0632\u0644\u062A \u0647\u0646\u0627\xBB",
          body: "".concat(label, ": \u0623\u0632\u0644 \u062A\u0627\u0631\u064A\u062E \u0627\u0644\u0646\u0647\u0627\u064A\u0629 \u0623\u0648 \u0623\u0644\u063A\u0650 \u0627\u0644\u062E\u064A\u0627\u0631. \u0627\u0644\u0627\u062B\u0646\u0627\u0646 \u0645\u0639\u0627\u064B \u064A\u0631\u0628\u0643\u0627\u0646 \u0627\u0644\u0645\u0633\u062D."),
          params: {
            label: label
          }
        });
      }
      if (s != null && en != null && en < s) {
        tips.push({
          id: "date-order-".concat(e.id),
          level: "warn",
          title: "\u062A\u0627\u0631\u064A\u062E \u0627\u0644\u0646\u0647\u0627\u064A\u0629 \u0642\u0628\u0644 \u0627\u0644\u0628\u062F\u0627\u064A\u0629",
          body: "".concat(label, ": \u0631\u0627\u062C\u0639 \u0627\u0644\u0634\u0647\u0631/\u0627\u0644\u0633\u0646\u0629 \u2014 \u0627\u0644\u0646\u0647\u0627\u064A\u0629 \u0623\u0642\u062F\u0645 \u0645\u0646 \u0627\u0644\u0628\u062F\u0627\u064A\u0629."),
          params: {
            label: label
          }
        });
      }
    });
    return tips.slice(0, 4);
  }
  function countDupKeys(names) {
    var map = /* @__PURE__ */new Map();
    names.forEach(function (n) {
      var k = n.trim().toLowerCase();
      if (!k) return;
      map.set(k, (map.get(k) || 0) + 1);
    });
    return _toConsumableArray(map.entries()).filter(function (_ref) {
      var _ref2 = _slicedToArray(_ref, 2),
        n = _ref2[1];
      return n > 1;
    }).map(function (_ref3) {
      var _ref4 = _slicedToArray(_ref3, 1),
        k = _ref4[0];
      return k;
    });
  }
  function _duplicateFlags(cv) {
    var tips = [];
    var skillNames = (cv.skillsList || []).some(function (s) {
      return s.name.trim();
    }) ? (cv.skillsList || []).map(function (s) {
      return s.name;
    }) : cv.skills.split(/[,،\n]/);
    var skillDups = countDupKeys(skillNames);
    if (skillDups.length) {
      tips.push({
        id: "dup-skill",
        level: "warn",
        title: "\u0645\u0647\u0627\u0631\u0629 \u0645\u0643\u0631\u0651\u0631\u0629",
        body: "\xAB".concat(skillDups[0], "\xBB \u0648\u0631\u062F\u062A \u0645\u0631\u062A\u064A\u0646. \u0623\u0628\u0642\u0650 \u0648\u0627\u062D\u062F\u0629."),
        params: {
          name: skillDups[0]
        }
      });
    }
    if (countDupKeys(cv.courses.map(function (c) {
      return "".concat(c.name, " ").concat(c.issuer);
    })).length) {
      tips.push({
        id: "dup-course",
        level: "warn",
        title: "\u062F\u0648\u0631\u0629 \u0645\u0643\u0631\u0651\u0631\u0629",
        body: "\u0646\u0641\u0633 \u0627\u0644\u062F\u0648\u0631\u0629 \u0638\u0647\u0631\u062A \u0645\u0631\u062A\u064A\u0646. \u0627\u062D\u0630\u0641 \u0627\u0644\u062A\u0643\u0631\u0627\u0631 \u0642\u0628\u0644 \u0627\u0644\u062A\u0635\u062F\u064A\u0631."
      });
    }
    if (countDupKeys(cv.certificates.map(function (c) {
      return c.name;
    })).length) {
      tips.push({
        id: "dup-cert",
        level: "warn",
        title: "\u0634\u0647\u0627\u062F\u0629 \u0645\u0643\u0631\u0651\u0631\u0629",
        body: "\u0646\u0641\u0633 \u0627\u0644\u0634\u0647\u0627\u062F\u0629 \u0638\u0647\u0631\u062A \u0645\u0631\u062A\u064A\u0646."
      });
    }
    if (countDupKeys(cv.projects.map(function (p) {
      return p.name;
    })).length) {
      tips.push({
        id: "dup-proj",
        level: "warn",
        title: "\u0645\u0634\u0631\u0648\u0639 \u0645\u0643\u0631\u0651\u0631",
        body: "\u0646\u0641\u0633 \u0627\u0644\u0645\u0634\u0631\u0648\u0639 \u0638\u0647\u0631 \u0645\u0631\u062A\u064A\u0646."
      });
    }
    if (countDupKeys(cv.experiences.map(function (e) {
      return "".concat(e.title, " ").concat(e.company);
    }).filter(function (s) {
      return s.trim();
    })).length) {
      tips.push({
        id: "dup-exp",
        level: "warn",
        title: "\u062E\u0628\u0631\u0629 \u0645\u0643\u0631\u0651\u0631\u0629",
        body: "\u0648\u0638\u064A\u0641\u0629 \u0628\u0646\u0641\u0633 \u0627\u0644\u0645\u0633\u0645\u0651\u0649 \u0648\u0627\u0644\u062C\u0647\u0629 \u0638\u0647\u0631\u062A \u0645\u0631\u062A\u064A\u0646."
      });
    }
    return tips;
  }
  function _weakPhraseFlags(cv) {
    var tips = [];
    if (cv.summary.trim() && _GENERIC_SUMMARY_RE.test(cv.summary)) {
      tips.push({
        id: "weak-summary",
        level: "warn",
        title: "\u0639\u0628\u0627\u0631\u0629 \u0639\u0627\u0645\u0629 \u0641\u064A \u0627\u0644\u0645\u0644\u062E\u0635",
        body: "\u062A\u062C\u0646\u0651\u0628 \xAB\u0634\u063A\u0648\u0641 / \u0645\u062D\u062A\u0631\u0641 / \u062F\u064A\u0646\u0627\u0645\u064A\u0643\u064A / team player\xBB. \u0627\u0633\u062A\u0628\u062F\u0644\u0647\u0627 \u0628\u0645\u0627 \u0641\u0639\u0644\u062A \u0648\u0628\u0623\u064A \u0646\u062A\u064A\u062C\u0629 \u0645\u0630\u0643\u0648\u0631\u0629 \u0641\u0639\u0644\u0627\u064B."
      });
    }
    var hit = cv.experiences.some(function (e) {
      return _GENERIC_SUMMARY_RE.test(e.bullets) || /مسؤول عن|responsible for|hard worker|team player/i.test(e.bullets);
    });
    if (hit) {
      tips.push({
        id: "weak-bullet",
        level: "warn",
        title: "\u0646\u0642\u0627\u0637 \u062E\u0628\u0631\u0629 \u0628\u0639\u0628\u0627\u0631\u0627\u062A \u0636\u0639\u064A\u0641\u0629",
        body: "\xAB\u0645\u0633\u0624\u0648\u0644 \u0639\u0646\xBB \u0648\xABhard worker\xBB \u0644\u0627 \u062A\u064F\u0645\u0633\u062D. \u0641\u0639\u0644 + \u0645\u0627\u0630\u0627 \u0641\u0639\u0644\u062A + \u0631\u0642\u0645 \u0625\u0646 \u0648\u064F\u062C\u062F \u0641\u064A \u0643\u0644\u0627\u0645\u0643."
      });
    }
    return tips;
  }
  var _RAIL_STATUS_AR = {
    done: "\u0645\u0643\u062A\u0645\u0644",
    missing: "\u0646\u0627\u0642\u0635",
    optional: "\u0627\u062E\u062A\u064A\u0627\u0631\u064A",
    recommended: "\u0645\u0648\u0635\u0649"
  };
  function _sectionRailStatus(cv) {
    var ticks = _completeness(cv);
    var tickOk = function tickOk(id) {
      var _a;
      return Boolean((_a = ticks.find(function (t) {
        return t.id === id;
      })) == null ? void 0 : _a.ok);
    };
    var studentish = cv.persona === "student" || cv.persona === "graduate" || cv.persona === "no_experience";
    var langOk = cv.languages.some(function (l) {
      return l.name.trim();
    });
    var projOk = cv.projects.some(function (p) {
      return p.name.trim();
    });
    var extraOk = cv.certificates.some(function (c) {
      return c.name.trim();
    }) || cv.courses.some(function (c) {
      return c.name.trim();
    }) || cv.publications.some(function (p) {
      return p.title.trim();
    }) || cv.customSections.some(function (s) {
      return s.title.trim();
    }) || cv.achievements.some(function (a) {
      return a.title.trim();
    });
    return _STUDIO_SECTIONS.map(function (s) {
      if (s.id === "cv-sec-identity") {
        return {
          id: s.id,
          ar: s.ar,
          status: tickOk("name") && tickOk("title") ? "done" : "missing"
        };
      }
      if (s.id === "cv-sec-contact") {
        return {
          id: s.id,
          ar: s.ar,
          status: tickOk("contact") ? "done" : "missing"
        };
      }
      if (s.id === "cv-sec-market" || s.id === "cv-sec-template") {
        return {
          id: s.id,
          ar: s.ar,
          status: "done"
        };
      }
      if (s.id === "cv-sec-experience") {
        if (tickOk("exp")) return {
          id: s.id,
          ar: s.ar,
          status: "done"
        };
        return {
          id: s.id,
          ar: s.ar,
          status: studentish ? "optional" : "missing"
        };
      }
      if (s.id === "cv-sec-education") {
        if (tickOk("edu")) return {
          id: s.id,
          ar: s.ar,
          status: "done"
        };
        return {
          id: s.id,
          ar: s.ar,
          status: studentish ? "recommended" : "missing"
        };
      }
      if (s.id === "cv-sec-skills") {
        return {
          id: s.id,
          ar: s.ar,
          status: tickOk("skills") ? "done" : "missing"
        };
      }
      if (s.id === "cv-sec-languages") {
        return {
          id: s.id,
          ar: s.ar,
          status: langOk ? "done" : "optional"
        };
      }
      if (s.id === "cv-sec-projects") {
        if (projOk) return {
          id: s.id,
          ar: s.ar,
          status: "done"
        };
        return {
          id: s.id,
          ar: s.ar,
          status: studentish || cv.persona === "freelancer" ? "recommended" : "optional"
        };
      }
      if (s.id === "cv-sec-extra") {
        if (extraOk) return {
          id: s.id,
          ar: s.ar,
          status: "done"
        };
        if (cv.template === "academic" || cv.persona === "specialist") return {
          id: s.id,
          ar: s.ar,
          status: "recommended"
        };
        return {
          id: s.id,
          ar: s.ar,
          status: "optional"
        };
      }
      return {
        id: s.id,
        ar: s.ar,
        status: "optional"
      };
    });
  }
  function _tipDestination(tipId) {
    if (_TIP_JUMP[tipId]) return _TIP_JUMP[tipId];
    if (tipId.startsWith("date-") || tipId === "dup-exp" || tipId === "weak-bullet") return {
      tab: "build",
      anchor: "cv-sec-experience"
    };
    if (tipId.startsWith("dup-course") || tipId === "dup-course") return {
      tab: "build",
      anchor: "cv-sec-courses"
    };
    if (tipId.startsWith("dup-skill") || tipId === "skill-evidence") return {
      tab: "build",
      anchor: "cv-sec-skills"
    };
    if (tipId.startsWith("dup-cert")) return {
      tab: "build",
      anchor: "cv-sec-certs"
    };
    if (tipId.startsWith("dup-proj")) return {
      tab: "build",
      anchor: "cv-sec-projects"
    };
    if (tipId.startsWith("weak")) return {
      tab: "build",
      anchor: "cv-sec-identity"
    };
    if (tipId === "gpa") return {
      tab: "build",
      anchor: "cv-sec-education"
    };
    return {
      tab: "build",
      anchor: "cv-sec-identity"
    };
  }
  function _completeness(cv) {
    var studentish = cv.persona === "student" || cv.persona === "graduate" || cv.persona === "no_experience";
    var skillOk = cv.skills.trim().length > 2 || Boolean((cv.skillsList || []).some(function (s) {
      return s.name.trim();
    }));
    return [{
      id: "name",
      ar: "\u0627\u0644\u0627\u0633\u0645",
      ok: cv.fullName.trim().length >= 3
    }, {
      id: "title",
      ar: "\u0627\u0644\u0645\u0633\u0645\u0651\u0649",
      ok: cv.headline.trim().length >= 4
    }, {
      id: "contact",
      ar: "\u0627\u0644\u062A\u0648\u0627\u0635\u0644",
      ok: Boolean(cv.email && cv.phone)
    }, {
      id: "summary",
      ar: "\u0627\u0644\u0645\u0644\u062E\u0635",
      ok: cv.summary.trim().length >= 40
    }, {
      id: "exp",
      ar: "\u0627\u0644\u062E\u0628\u0631\u0629 / \u0627\u0644\u0645\u0634\u0627\u0631\u064A\u0639",
      ok: cv.experiences.some(function (e) {
        return e.title || e.company;
      }) || cv.projects.some(function (p) {
        return p.name;
      })
    }, {
      id: "edu",
      ar: "\u0627\u0644\u062A\u0639\u0644\u064A\u0645",
      ok: cv.education.some(function (e) {
        return e.school.trim();
      }),
      recommended: studentish
    }, {
      id: "skills",
      ar: "\u0627\u0644\u0645\u0647\u0627\u0631\u0627\u062A",
      ok: skillOk
    }, {
      id: "projects",
      ar: "\u0645\u0634\u0627\u0631\u064A\u0639",
      ok: cv.projects.some(function (p) {
        return p.name.trim();
      }),
      optional: true,
      recommended: studentish || cv.persona === "freelancer"
    }, {
      id: "certs",
      ar: "\u0634\u0647\u0627\u062F\u0627\u062A",
      ok: cv.certificates.some(function (c) {
        return c.name.trim();
      }),
      optional: true,
      recommended: cv.persona === "specialist"
    }, {
      id: "courses",
      ar: "\u062F\u0648\u0631\u0627\u062A",
      ok: cv.courses.some(function (c) {
        return c.name.trim();
      }),
      optional: true,
      recommended: studentish
    }];
  }
  function _scoreCv(cv) {
    var tips = [];
    var score = 12;
    if (cv.fullName.trim().length >= 3) score += 8;else tips.push({
      id: "name",
      level: "stop",
      title: "\u0627\u0644\u0627\u0633\u0645 \u063A\u064A\u0631 \u0638\u0627\u0647\u0631",
      body: "\u0623\u0648\u0644 \u0645\u0627 \u064A\u0631\u0627\u0647 \u0627\u0644\u0640HR \u0647\u0648 \u0627\u0633\u0645\u0643. \u0627\u0643\u062A\u0628\u0647 \u0643\u0627\u0645\u0644\u0627\u064B \u0643\u0645\u0627 \u0641\u064A \u0627\u0644\u0647\u0648\u064A\u0629 \u0623\u0648 \u062C\u0648\u0627\u0632 \u0627\u0644\u0633\u0641\u0631."
    });
    if (cv.headline.trim().length >= 4) score += 12;else tips.push({
      id: "headline",
      level: "stop",
      title: "\u0627\u0644\u0645\u0633\u0645\u0651\u0649 \u0627\u0644\u0648\u0638\u064A\u0641\u064A \u0645\u0641\u0642\u0648\u062F \u0645\u0646 \u0623\u0648\u0644 \u0633\u0637\u0631\u064A\u0646",
      body: "80\u066A \u0645\u0646 \u0645\u0633\u062D \u0627\u0644\u06406 \u062B\u0648\u0627\u0646\u064D \u064A\u0630\u0647\u0628 \u0644\u0644\u0627\u0633\u0645 \u0648\u0627\u0644\u0645\u0633\u0645\u0651\u0649 \u0627\u0644\u062D\u0627\u0644\u064A/\u0627\u0644\u0645\u0633\u062A\u0647\u062F\u0641. \u0627\u0643\u062A\u0628 \u0627\u0644\u0645\u0633\u0645\u0651\u0649 \u0627\u0644\u0630\u064A \u062A\u0631\u064A\u062F \u0623\u0646 \u062A\u064F\u0635\u0646\u0651\u064E\u0641 \u062A\u062D\u062A\u0647 \u2014 \u0644\u0627 \xAB\u0628\u0627\u062D\u062B \u0639\u0646 \u0639\u0645\u0644\xBB."
    });
    if (cv.email && cv.phone) score += 6;else tips.push({
      id: "contact",
      level: "stop",
      title: "\u0627\u0644\u062A\u0648\u0627\u0635\u0644 \u0646\u0627\u0642\u0635",
      body: "\u0647\u0627\u062A\u0641 \u0645\u0639 \u0645\u0641\u062A\u0627\u062D \u0627\u0644\u062F\u0648\u0644\u0629 \u0648\u0628\u0631\u064A\u062F \u0645\u0647\u0646\u064A. \u0644\u0627 \u062A\u0636\u0639\u0647\u0645 \u0641\u064A \u062A\u0630\u064A\u064A\u0644 \u064A\u062A\u062C\u0627\u0647\u0644\u0647 ATS."
    });
    if (cv.city.trim()) score += 4;else tips.push({
      id: "city",
      level: "warn",
      title: "\u0627\u0644\u0645\u062F\u064A\u0646\u0629 \u063A\u064A\u0631 \u0648\u0627\u0636\u062D\u0629",
      body: "\u0641\u064A \u0627\u0644\u062E\u0644\u064A\u062C \u0627\u0644\u0645\u0648\u0642\u0639 \u0648\u0627\u0644\u0625\u0642\u0627\u0645\u0629 \u064A\u0642\u0631\u0651\u0631\u0627\u0646 \u0625\u0646 \u0643\u0646\u062A \u062A\u062F\u062E\u0644 \u0627\u0644\u0642\u0627\u0626\u0645\u0629 \u0623\u0645 \u0644\u0627 \u2014 \u0645\u0646 \u0623\u0648\u0644 \u0646\u0638\u0631\u0629."
    });
    var summary = cv.summary.trim();
    if (summary.length >= 40) {
      score += 6;
      if (hasNumber(summary)) score += 6;else tips.push({
        id: "summary-num",
        level: "warn",
        title: "\u0627\u0644\u0645\u0644\u062E\u0635 \u0628\u0644\u0627 \u0631\u0642\u0645",
        body: "\xAB\u0645\u062D\u062A\u0631\u0641 \u0646\u062A\u0627\u0626\u062C\xBB \u0644\u0627 \u064A\u0648\u0642\u0641 \u0623\u062D\u062F\u0627\u064B. \u0631\u0642\u0645 \u0648\u0627\u062D\u062F \u0641\u064A \u0627\u0644\u0633\u0637\u0631\u064A\u0646 \u0627\u0644\u0623\u0648\u0644\u064A\u0646 (\u0633\u0646\u0648\u0627\u062A\u060C \u0641\u0631\u064A\u0642\u060C \u0646\u0633\u0628\u0629\u060C \u0645\u0628\u0644\u063A) \u064A\u063A\u064A\u0651\u0631 \u0627\u0644\u0642\u0631\u0627\u0631."
      });
      if (summary.length > 520) tips.push({
        id: "summary-long",
        level: "warn",
        title: "\u0627\u0644\u0645\u0644\u062E\u0635 \u0635\u0627\u0631 \u0641\u0642\u0631\u0629",
        body: "3\u20134 \u0623\u0633\u0637\u0631 \u0643\u062D\u062F \u0623\u0642\u0635\u0649. \u0627\u0644\u062C\u062F\u0627\u0631 \u0627\u0644\u0646\u0635\u064A \u064A\u064F\u0631\u0645\u0649 \u0642\u0628\u0644 \u0627\u0644\u062E\u0628\u0631\u0629."
      });
    } else {
      tips.push({
        id: "summary",
        level: "stop",
        title: "\u0644\u0627 \u064A\u0648\u062C\u062F \u0639\u0631\u0636 \u0642\u064A\u0645\u0629 \u0641\u064A \u0627\u0644\u0623\u0639\u0644\u0649",
        body: "\u0628\u062F\u0648\u0646 \u0645\u0644\u062E\u0635 \u0642\u0635\u064A\u0631\u060C \u0627\u0644\u0639\u064A\u0646 \u062A\u0642\u0641\u0632 \u062B\u0645 \u062A\u063A\u0627\u062F\u0631. \u0635\u0650\u063A 3 \u0623\u0633\u0637\u0631: \u0645\u0646 \u0623\u0646\u062A\u060C \u0644\u0623\u064A \u062F\u0648\u0631\u060C \u0628\u0623\u064A\u0629 \u0646\u062A\u064A\u062C\u0629."
      });
    }
    var realExp = cv.experiences.filter(function (e) {
      return e.title.trim() || e.company.trim();
    });
    var realProjects = (cv.projects || []).filter(function (p) {
      return p.name.trim();
    });
    if (realExp.length) {
      score += 8;
      var dated = realExp.filter(function (e) {
        return e.start;
      });
      if (dated.length === realExp.length) score += 6;else tips.push({
        id: "dates",
        level: "warn",
        title: "\u062E\u0628\u0631\u0629 \u0628\u0644\u0627 \u062A\u0648\u0627\u0631\u064A\u062E",
        body: "\u0627\u0644\u0633\u064A\u0631\u0629 \u0627\u0644\u0648\u0638\u064A\u0641\u064A\u0629 \u062A\u064F\u0643\u0631\u0647 \u0644\u0623\u0646\u0647\u0627 \u062A\u062E\u0641\u064A \u0627\u0644\u062A\u0648\u0627\u0631\u064A\u062E. \u062A\u0631\u062A\u064A\u0628 \u0632\u0645\u0646\u064A \u0639\u0643\u0633\u064A \u0645\u0639 \u0634\u0647\u0631/\u0633\u0646\u0629."
      });
      var withNums = realExp.filter(function (e) {
        return hasNumber(e.bullets);
      });
      if (withNums.length) score += 8;else tips.push({
        id: "bullets",
        level: "stop",
        title: "\u0627\u0644\u0645\u0647\u0627\u0645 \u0628\u0644\u0627 \u0623\u062B\u0631",
        body: "\xAB\u0645\u0633\u0624\u0648\u0644 \u0639\u0646 \u0627\u0644\u0645\u0628\u064A\u0639\u0627\u062A\xBB \u0644\u0627 \u064A\u064F\u0642\u0631\u0623. \u0635\u064A\u063A\u0629 \u0627\u0644\u0640HR: \u0641\u0639\u0644 \u0642\u0648\u064A + \u0645\u0627\u0630\u0627 \u0641\u0639\u0644\u062A + \u0631\u0642\u0645. 94\u066A \u0645\u0646 \u0627\u0644\u0633\u064A\u0631 \u062A\u064F\u0631\u0641\u0636 \u0644\u0636\u0639\u0641 \u0627\u0644\u0646\u0642\u0627\u0637 \u0644\u0627 \u0644\u0646\u0642\u0635 \u0627\u0644\u0634\u0647\u0627\u062F\u0627\u062A."
      });
      var long = realExp.some(function (e) {
        return e.bullets.split("\n").some(function (l) {
          return l.trim().length > 180;
        });
      });
      if (long) tips.push({
        id: "wall",
        level: "warn",
        title: "\u0646\u0642\u0637\u0629 \u0623\u0637\u0648\u0644 \u0645\u0646 \u0633\u0637\u0631\u064A\u0646",
        body: "\u0625\u0646 \u062A\u062C\u0627\u0648\u0632\u062A \u0627\u0644\u0646\u0642\u0637\u0629 \u0633\u0637\u0631\u064A\u0646\u060C \u0623\u063A\u0644\u0628 \u0627\u0644\u0645\u0633\u0624\u0644\u064A\u0646 \u064A\u062A\u062C\u0627\u0648\u0632\u0648\u0646\u0647\u0627."
      });
      var gaps = _careerGaps(cv);
      if (gaps.length) {
        tips.push({
          id: "gap",
          level: "warn",
          title: "\u0641\u062A\u0631\u0629 \u0628\u064A\u0646 \u062E\u0628\u0631\u062A\u064A\u0646",
          body: "\u0647\u0644 \u062A\u0631\u064A\u062F \u062A\u0641\u0633\u064A\u0631 \u0647\u0630\u0647 \u0627\u0644\u0641\u062A\u0631\u0629\u061F \u0644\u064A\u0633 \u0627\u0641\u062A\u0631\u0627\u0636 \u0645\u0634\u0643\u0644\u0629 \u2014 \u0627\u0644\u062F\u0631\u0627\u0633\u0629 \u0648\u0627\u0644\u0639\u0645\u0644 \u0627\u0644\u062D\u0631 \u0648\u0627\u0644\u0639\u0627\u0626\u0644\u0629 \u0643\u0644\u0647\u0627 \u0625\u062C\u0627\u0628\u0627\u062A \u0645\u0634\u0631\u0648\u0639\u0629\u060C \u0648\xAB\u0623\u0641\u0636\u0644 \u0639\u062F\u0645 \u0627\u0644\u0634\u0631\u062D\xBB \u062E\u064A\u0627\u0631 \u0623\u064A\u0636\u0627\u064B."
        });
      }
    } else if (realProjects.length) {
      score += 6;
      tips.push({
        id: "exp",
        level: "warn",
        title: "\u0644\u0627 \u062E\u0628\u0631\u0629 \u0648\u0638\u064A\u0641\u064A\u0629 \u2014 \u0627\u0644\u0645\u0634\u0627\u0631\u064A\u0639 \u062A\u062D\u0645\u0644 \u0627\u0644\u0645\u0644\u0641",
        body: "\u0644\u0644\u0637\u0627\u0644\u0628 \u0648\u0627\u0644\u062E\u0631\u0651\u064A\u062C: \u0627\u062C\u0639\u0644 \u0627\u0644\u0645\u0634\u0631\u0648\u0639 \u064A\u0635\u0641 \u0645\u0634\u0643\u0644\u0629\u060C \u062F\u0648\u0631\u0643\u060C \u0623\u062F\u0627\u0629\u060C \u0648\u0646\u062A\u064A\u062C\u0629."
      });
    } else {
      tips.push({
        id: "exp",
        level: "warn",
        title: "\u0644\u0627 \u062A\u0648\u062C\u062F \u062E\u0628\u0631\u0629 \u0628\u0639\u062F",
        body: "\u0644\u0644\u062E\u0631\u0651\u064A\u062C: \u0627\u0645\u0644\u0623 \u0627\u0644\u0645\u0634\u0627\u0631\u064A\u0639 \u0648\u0627\u0644\u062A\u062F\u0631\u064A\u0628 \u0627\u0644\u062A\u0637\u0628\u064A\u0642\u064A \u0648\u0627\u0644\u062A\u0637\u0648\u0639. \u0627\u0644\u0641\u0631\u0627\u063A \u0641\u064A \u0627\u0644\u062E\u0628\u0631\u0629 \u0645\u0639 \u0639\u0646\u0648\u0627\u0646 \xAB\u0645\u0648\u0638\u0641\xBB \u064A\u064F\u0631\u0645\u0649 \u0641\u0648\u0631\u0627\u064B."
      });
    }
    var edu = cv.education.filter(function (e) {
      return e.school.trim();
    });
    if (edu.length) {
      score += 5;
      if (edu.some(function (e) {
        return e.gpa.trim();
      })) score += 3;
    } else tips.push({
      id: "edu",
      level: "warn",
      title: "\u0627\u0644\u062A\u0639\u0644\u064A\u0645 \u063A\u064A\u0631 \u0645\u0630\u0643\u0648\u0631",
      body: "\u0627\u0644\u062F\u0631\u062C\u0629 \u0648\u0627\u0644\u062C\u0647\u0629 \u0648\u0633\u0646\u0629 \u0627\u0644\u062A\u062E\u0631\u062C \u062A\u064F\u0645\u0633\u062D \u0641\u064A \u0627\u0644\u062B\u0648\u0627\u0646\u064A \u0627\u0644\u0623\u0648\u0644\u0649 \u0645\u0639 \u0627\u0644\u0645\u0633\u0645\u0651\u0649."
    });
    if (cv.skills.trim() || (cv.skillsList || []).some(function (s) {
      return s.name.trim();
    })) score += 6;else tips.push({
      id: "skills",
      level: "warn",
      title: "\u0644\u0627 \u0645\u0647\u0627\u0631\u0627\u062A \u0642\u0627\u0628\u0644\u0629 \u0644\u0644\u0641\u0644\u062A\u0631\u0629",
      body: "ATS \u064A\u0628\u062D\u062B \u0643\u0644\u0645\u0627\u062A \u0627\u0644\u0625\u0639\u0644\u0627\u0646. \u0636\u0639 8\u201312 \u0645\u0647\u0627\u0631\u0629 \u062D\u0642\u064A\u0642\u064A\u0629 \u0648\u0631\u062F\u062A \u0641\u064A \u0627\u0644\u0648\u0638\u064A\u0641\u0629 \u0627\u0644\u0645\u0633\u062A\u0647\u062F\u0641\u0629."
    });
    if (cv.languages.some(function (l) {
      return l.name.trim();
    })) score += 3;
    if (cv.market === "gulf" || cv.market === "creative") {
      if (cv.showPhoto && !cv.photo) tips.push({
        id: "photo",
        level: "warn",
        title: "\u0635\u0648\u0631\u0629 \u0627\u0644\u062E\u0644\u064A\u062C \u0646\u0627\u0642\u0635\u0629",
        body: "\u0641\u064A \u0645\u0639\u0638\u0645 \u0623\u062F\u0648\u0627\u0631 \u0627\u0644\u0625\u0645\u0627\u0631\u0627\u062A \u0648\u0627\u0644\u0633\u0639\u0648\u062F\u064A\u0629 \u0648\u0642\u0637\u0631 \u0627\u0644\u0635\u0648\u0631\u0629 \u0627\u0644\u0645\u0647\u0646\u064A\u0629 \u0645\u0639\u064A\u0627\u0631. \u0633\u064A\u0644\u0641\u064A \u0623\u0648 \u0635\u0648\u0631\u0629 \u062C\u0648\u0627\u0632 \u0642\u062F \u062A\u0624\u0630\u064A \u0623\u0643\u062B\u0631 \u0645\u0646 \u062D\u0630\u0641 \u0627\u0644\u0635\u0648\u0631\u0629."
      });
      if (cv.showPhoto && cv.photo && cv.photoEnhanced) score += 3;
      if (!cv.nationality.trim()) tips.push({
        id: "nat",
        level: "warn",
        title: "\u0627\u0644\u062C\u0646\u0633\u064A\u0629 \u063A\u064A\u0631 \u0638\u0627\u0647\u0631\u0629",
        body: "\u0641\u064A \u0627\u0644\u062E\u0644\u064A\u062C \u0627\u0644\u062C\u0646\u0633\u064A\u0629 \u062A\u0631\u062A\u0628\u0637 \u0628\u0627\u0644\u062A\u0623\u0634\u064A\u0631\u0629 \u0648\u0627\u0644\u0643\u0648\u062A\u0627. \u0625\u062E\u0641\u0627\u0624\u0647\u0627 \u064A\u0628\u062F\u0648 \u0643\u0633\u064A\u0631\u0629 \u063A\u0631\u0628\u064A\u0629 \u0623\u064F\u0631\u0633\u0644\u062A \u0628\u0627\u0644\u062E\u0637\u0623."
      });
      if (!cv.visa.trim()) tips.push({
        id: "visa",
        level: "warn",
        title: "\u062D\u0627\u0644\u0629 \u0627\u0644\u0625\u0642\u0627\u0645\u0629",
        body: "\u0642\u0627\u0628\u0644 \u0644\u0644\u062A\u062D\u0648\u064A\u0644 / \u0625\u0642\u0627\u0645\u0629 \u0633\u0627\u0631\u064A\u0629 / \u062E\u0627\u0631\u062C \u0627\u0644\u062F\u0648\u0644\u0629 \u2014 \u063A\u0627\u0644\u0628\u0627\u064B \u0623\u0648\u0644 \u0641\u0644\u062A\u0631 \u0628\u0639\u062F \u0627\u0644\u0645\u0633\u0645\u0651\u0649."
      });else score += 4;
    }
    if (cv.market === "ats" || cv.market === "jadarat") {
      if (cv.showPhoto) tips.push({
        id: "photo-ats",
        level: "warn",
        title: "\u0627\u0644\u0635\u0648\u0631\u0629 \u062A\u0639\u064A\u0642 ATS",
        body: "\u0644\u0644\u0634\u0631\u0643\u0627\u062A \u0627\u0644\u0639\u0627\u0644\u0645\u064A\u0629 \u0648\u062C\u062F\u0627\u0631\u0627\u062A: \u0627\u062D\u0630\u0641 \u0627\u0644\u0635\u0648\u0631\u0629 \u0648\u0627\u0644\u0639\u0645\u0631 \u0648\u0627\u0644\u062D\u0627\u0644\u0629 \u0627\u0644\u0627\u062C\u062A\u0645\u0627\u0639\u064A\u0629. \u0627\u0644\u0622\u0644\u0629 \u0644\u0627 \u062A\u0643\u0627\u0641\u0626\u0647\u0627 \u0648\u0627\u0644\u0628\u0639\u0636 \u064A\u062E\u0641\u0636 \u0627\u0644\u0645\u0644\u0641 \u0628\u0633\u0628\u0628\u0647\u0627."
      });
      if (cv.template === "modern" || cv.template === "gold") tips.push({
        id: "cols",
        level: "stop",
        title: "\u0627\u0644\u0642\u0627\u0644\u0628 \u0627\u0644\u0625\u0628\u062F\u0627\u0639\u064A \u064A\u064F\u0643\u0633\u0651\u0631 \u0627\u0644\u0642\u0631\u0627\u0621\u0629 \u0627\u0644\u0622\u0644\u064A\u0629",
        body: "\u0639\u0645\u0648\u062F\u0627\u0646 \u0648\u062C\u062F\u0627\u0648\u0644 \u0648\u0623\u064A\u0642\u0648\u0646\u0627\u062A \u062A\u064F\u0642\u0631\u0623 \u0628\u062A\u0631\u062A\u064A\u0628 \u062E\u0627\u0637\u0626. \u0627\u062E\u062A\u0631 \u0646\u0648\u0627\u0629 \u0646\u0627\u062C\u064A \u0623\u0648 \u062C\u062F\u0627\u0631\u0627\u062A \u0644\u0647\u0630\u0627 \u0627\u0644\u0633\u0648\u0642."
      });
    }
    var courses = cv.courses.filter(function (c) {
      return c.name.trim();
    });
    if (courses.length) {
      score += 3;
      if (courses.some(function (c) {
        return !c.issuer.trim() || !c.gained.trim();
      })) tips.push({
        id: "course",
        level: "warn",
        title: "\u062F\u0648\u0631\u0629 \u0628\u0644\u0627 \u062C\u0647\u0629 \u0623\u0648 \u0628\u0644\u0627 \u0641\u0627\u0626\u062F\u0629",
        body: "\u0627\u0644\u0640HR \u064A\u0633\u0623\u0644: \u0645\u0646 \u0645\u0646\u062D\u0647\u0627\u061F \u0647\u0644 \u0645\u0639\u062A\u0645\u062F\u0629\u061F \u0645\u0627\u0630\u0627 \u0635\u0631\u062A \u062A\u0641\u0639\u0644 \u0628\u0639\u062F\u0647\u0627\u061F \u0627\u0633\u0645 \u0627\u0644\u062F\u0648\u0631\u0629 \u0648\u062D\u062F\u0647\u0627 \u0644\u0627 \u064A\u0636\u064A\u0641 \u0633\u0637\u0631\u0627\u064B."
      });else score += 3;
    }
    var kw = _jobKeywordCoverage(cv);
    if (cv.jobPosting.trim().length > 40) {
      if (kw.ratio >= 0.28) score += 8;else tips.push({
        id: "kw",
        level: "warn",
        title: "\u0636\u0639\u0641 \u0627\u0644\u062A\u0637\u0627\u0628\u0642 \u0645\u0639 \u0627\u0644\u0625\u0639\u0644\u0627\u0646",
        body: "\u0627\u0646\u0642\u0644 \u0645\u0635\u0637\u0644\u062D\u0627\u062A \u0627\u0644\u062F\u0648\u0631 \u0625\u0644\u0649 \u0627\u0644\u0645\u0644\u062E\u0635 \u0648\u0627\u0644\u0645\u0647\u0627\u0631\u0627\u062A \u0648\u0627\u0644\u0646\u0642\u0627\u0637 \u2014 \u0628\u0635\u062F\u0642. \u0646\u0627\u062C\u064A \u0644\u0627 \u064A\u062E\u062A\u0631\u0639 \u0645\u0647\u0627\u0631\u0629 \u063A\u0627\u0626\u0628\u0629."
      });
    }
    _dateFlags(cv).forEach(function (t) {
      return tips.push(t);
    });
    _duplicateFlags(cv).forEach(function (t) {
      return tips.push(t);
    });
    _weakPhraseFlags(cv).forEach(function (t) {
      return tips.push(t);
    });
    var experts = (cv.skillsList || []).filter(function (s) {
      return s.level === "expert" && s.name.trim() && !s.evidence.trim();
    });
    if (experts.length) {
      tips.push({
        id: "skill-evidence",
        level: "warn",
        title: "\u0645\u0647\u0627\u0631\u0629 \u062E\u0628\u064A\u0631 \u0628\u0644\u0627 \u062F\u0644\u064A\u0644",
        body: "\xAB".concat(experts[0].name, "\xBB \u0645\u0639\u0644\u0651\u0645\u0629 \u062E\u0628\u064A\u0631. \u0623\u064A\u0646 \u0627\u0633\u062A\u062E\u062F\u0645\u062A\u0647\u0627\u061F \u0627\u0631\u0628\u0637\u0647\u0627 \u0628\u062E\u0628\u0631\u0629 \u0623\u0648 \u0645\u0634\u0631\u0648\u0639 \u2014 \u0627\u062E\u062A\u064A\u0627\u0631\u064A \u0644\u0643\u0646 \u0623\u0642\u0648\u0649."),
        params: {
          name: experts[0].name
        }
      });
    }
    score = Math.max(8, Math.min(100, score));
    if (tips.length === 0) {
      tips.push({
        id: "ready",
        level: "ok",
        title: "\u0627\u0644\u0633\u0637\u0631\u0627\u0646 \u0627\u0644\u0623\u0648\u0644\u0627\u0646 \u062C\u0627\u0647\u0632\u0627\u0646 \u0644\u0644\u0645\u0633\u062D",
        body: "\u0627\u0644\u0627\u0633\u0645\u060C \u0627\u0644\u0645\u0633\u0645\u0651\u0649\u060C \u0631\u0642\u0645 \u0641\u064A \u0627\u0644\u0645\u0644\u062E\u0635\u060C \u0648\u062A\u0648\u0627\u0635\u0644 \u0648\u0627\u0636\u062D. \u0644\u0644\u0622\u0644\u0629 \u0635\u062F\u0651\u0631 PDF \u0646\u0635\u0651\u064A \u0623\u0648 Word\u060C \u0644\u0627 \u062A\u0639\u062A\u0645\u062F \u0639\u0644\u0649 \u0635\u0648\u0631\u0629 \u0627\u0644\u0635\u0641\u062D\u0629 \u0648\u062D\u062F\u0647\u0627."
      });
    }
    return {
      score: score,
      tips: tips.slice(0, 8)
    };
  }
  function _bulletsOf(raw) {
    return raw.split(/\n|•|- /).map(function (s) {
      return s.replace(/^[•\-\u2013\u2014]\s*/, "").trim();
    }).filter(Boolean);
  }
  function _rangeLabel(start, end, current, lang) {
    if (!start && !end) return "";
    var now = lang === "ar" ? "\u062D\u062A\u0649 \u0627\u0644\u0622\u0646" : "Present";
    if (current) return "".concat(start, " \u2013 ").concat(now);
    return [start, end].filter(Boolean).join(" \u2013 ");
  }
  var _CV_STORAGE_KEY = "naje-cv-draft-v1";
  function _hydrateCv(raw) {
    var base = _emptyCv();
    if (!raw || _typeof(raw) !== "object") return base;
    return __spreadProps(__spreadValues(__spreadValues({}, base), raw), {
      experiences: Array.isArray(raw.experiences) && raw.experiences.length ? raw.experiences : base.experiences,
      education: Array.isArray(raw.education) && raw.education.length ? raw.education : base.education,
      courses: Array.isArray(raw.courses) ? raw.courses : [],
      certificates: Array.isArray(raw.certificates) ? raw.certificates : [],
      languages: Array.isArray(raw.languages) && raw.languages.length ? raw.languages : base.languages,
      projects: Array.isArray(raw.projects) ? raw.projects : [],
      achievements: Array.isArray(raw.achievements) ? raw.achievements : [],
      publications: Array.isArray(raw.publications) ? raw.publications : [],
      customSections: Array.isArray(raw.customSections) ? raw.customSections : [],
      skillsList: Array.isArray(raw.skillsList) ? raw.skillsList : [],
      careerBreak: typeof raw.careerBreak === "string" ? raw.careerBreak : "",
      linkedinAbout: typeof raw.linkedinAbout === "string" ? raw.linkedinAbout : "",
      shortBio: typeof raw.shortBio === "string" ? raw.shortBio : "",
      atsMode: Boolean(raw.atsMode),
      summaryStyle: _SUMMARY_STYLES.some(function (s) {
        return s.id === raw.summaryStyle;
      }) ? raw.summaryStyle : base.summaryStyle,
      summaryLength: _SUMMARY_LENGTHS.some(function (s) {
        return s.id === raw.summaryLength;
      }) ? raw.summaryLength : base.summaryLength,
      photoStyle: _PHOTO_STYLES.some(function (s) {
        return s.id === raw.photoStyle;
      }) ? raw.photoStyle : base.photoStyle,
      accentColor: typeof raw.accentColor === "string" && raw.accentColor.trim() ? raw.accentColor : base.accentColor
    });
  }
  var _NAJE_CV_TRUTH = "\u0623\u0646\u062A \u0646\u0627\u062C\u064A\u060C \u0645\u062D\u0631\u0631 \u0633\u064A\u0631 \u0630\u0627\u062A\u064A\u0629 \u0644\u0644\u062E\u0644\u064A\u062C \u0648\u0627\u0644\u0639\u0631\u0628\u064A\u0629. \u0642\u0648\u0627\u0639\u062F \u0644\u0627 \u062A\u064F\u0643\u0633\u0631:\n1) \u0644\u0627 \u062A\u062E\u062A\u0631\u0639 \u0648\u0638\u0627\u0626\u0641\u060C \u0634\u0631\u0643\u0627\u062A\u060C \u062C\u0647\u0627\u062A \u062A\u0639\u0644\u064A\u0645\u060C \u0645\u0639\u062F\u0644\u0627\u062A GPA\u060C \u0623\u0631\u0642\u0627\u0645 \u0623\u062F\u0627\u0621\u060C \u0634\u0647\u0627\u062F\u0627\u062A\u060C \u062F\u0648\u0631\u0627\u062A\u060C \u0623\u0648 \u0645\u0647\u0627\u0631\u0627\u062A \u0644\u0645 \u064A\u0630\u0643\u0631\u0647\u0627 \u0627\u0644\u0645\u0633\u062A\u062E\u062F\u0645 \u0635\u0631\u0627\u062D\u0629.\n2) \u0625\u0646 \u063A\u0627\u0628 \u0631\u0642\u0645 \u0645\u0646 \u0643\u0644\u0627\u0645 \u0627\u0644\u0645\u0633\u062A\u062E\u062F\u0645\u060C \u0644\u0627 \u062A\u0636\u0641 \u0631\u0642\u0645\u0627\u064B \u0648\u0644\u0627 \u0646\u0633\u0628\u0629 \u0648\u0644\u0627 \u0639\u062F\u062F \u0633\u0646\u0648\u0627\u062A \u063A\u064A\u0631 \u0645\u0630\u0643\u0648\u0631.\n3) \u0644\u0627 \u062A\u0643\u062A\u0628 \xAB\u0645\u0636\u0645\u0648\u0646 \u0645\u0642\u0627\u0628\u0644\u0629\xBB \u0648\u0644\u0627 \xAB\u0646\u0633\u0628\u0629 \u0642\u0628\u0648\u0644 ATS\xBB \u0648\u0644\u0627 \xABATS 97%\xBB.\n4) \u0623\u0639\u062F \u0641\u0642\u0637 \u0645\u0627 \u0637\u064F\u0644\u0628\u060C \u0628\u0627\u0644\u0639\u0631\u0628\u064A\u0629 \u0627\u0644\u0641\u0635\u064A\u062D\u0629 \u0627\u0644\u0639\u0645\u0644\u064A\u0629 \u0628\u0644\u0627 \u0643\u0644\u064A\u0634\u064A\u0647\u0627\u062A (\u0634\u063A\u0648\u0641\u060C \u0645\u062D\u062A\u0631\u0641\u060C \u062F\u064A\u0646\u0627\u0645\u064A\u0643\u064A\u060C \u0646\u062A\u0627\u0626\u062C \u0645\u062B\u0628\u062A\u0629).\n5) \u0625\u0646 \u0643\u0627\u0646\u062A \u0627\u0644\u0645\u0639\u0644\u0648\u0645\u0627\u062A \u0646\u0627\u0642\u0635\u0629\u060C \u0623\u0628\u0642\u0650 \u0627\u0644\u0646\u0635 \u0635\u0627\u062F\u0642\u0627\u064B \u0648\u0642\u0635\u064A\u0631\u0627\u064B \u0628\u062F\u0644 \u0627\u0644\u062A\u0644\u0641\u064A\u0642.";
  var _ATS_RISK_AR = {
    low: "\u0645\u0646\u062E\u0641\u0636\u0629",
    moderate: "\u0645\u062A\u0648\u0633\u0637\u0629",
    high: "\u0645\u0631\u062A\u0641\u0639\u0629"
  };
  function _isDemoCv(cv) {
    var n = cv.fullName || "";
    return n.includes("\u0645\u062B\u0627\u0644 \u0646\u0627\u062C\u064A") || n.includes("\u0628\u064A\u0627\u0646\u0627\u062A \u062A\u062C\u0631\u064A\u0628\u064A\u0629");
  }
  function _firstTwoLines(cv) {
    var summaryFirst = cv.summary.trim().split(/\n/).map(function (s) {
      return s.trim();
    }).find(Boolean) || "";
    return {
      name: cv.fullName.trim(),
      headline: cv.headline.trim(),
      summaryFirst: summaryFirst
    };
  }
  function _appendSkill(skills, keyword) {
    var add = keyword.trim();
    if (!add) return skills;
    var items = skills.split(/[,،\n]/).map(function (s) {
      return s.trim();
    }).filter(Boolean);
    if (items.some(function (s) {
      return s.toLowerCase() === add.toLowerCase();
    })) return skills;
    return [].concat(_toConsumableArray(items), [add]).join("\u060C ");
  }
  function _atsRiskLabel(level) {
    return "\u0645\u062E\u0627\u0637\u0631 \u062A\u062D\u0644\u064A\u0644 ATS: ".concat(_ATS_RISK_AR[level]);
  }
  var _TIP_JUMP = {
    name: {
      tab: "build",
      anchor: "cv-sec-identity"
    },
    headline: {
      tab: "build",
      anchor: "cv-sec-identity"
    },
    title: {
      tab: "build",
      anchor: "cv-sec-identity"
    },
    contact: {
      tab: "build",
      anchor: "cv-sec-contact"
    },
    city: {
      tab: "build",
      anchor: "cv-sec-contact"
    },
    summary: {
      tab: "build",
      anchor: "cv-sec-identity"
    },
    "summary-num": {
      tab: "build",
      anchor: "cv-sec-identity"
    },
    "summary-long": {
      tab: "build",
      anchor: "cv-sec-identity"
    },
    exp: {
      tab: "build",
      anchor: "cv-sec-experience"
    },
    dates: {
      tab: "build",
      anchor: "cv-sec-experience"
    },
    bullets: {
      tab: "build",
      anchor: "cv-sec-experience"
    },
    wall: {
      tab: "build",
      anchor: "cv-sec-experience"
    },
    gap: {
      tab: "build",
      anchor: "cv-sec-experience"
    },
    edu: {
      tab: "build",
      anchor: "cv-sec-education"
    },
    skills: {
      tab: "build",
      anchor: "cv-sec-skills"
    },
    certs: {
      tab: "build",
      anchor: "cv-sec-certs"
    },
    courses: {
      tab: "build",
      anchor: "cv-sec-courses"
    },
    course: {
      tab: "build",
      anchor: "cv-sec-courses"
    },
    photo: {
      tab: "build",
      anchor: "cv-sec-identity"
    },
    "photo-ats": {
      tab: "build",
      anchor: "cv-sec-template"
    },
    nat: {
      tab: "build",
      anchor: "cv-sec-personal"
    },
    visa: {
      tab: "build",
      anchor: "cv-sec-personal"
    },
    cols: {
      tab: "build",
      anchor: "cv-sec-template"
    },
    kw: {
      tab: "coach",
      anchor: "cv-sec-jobmatch"
    },
    projects: {
      tab: "build",
      anchor: "cv-sec-projects"
    },
    "dup-skill": {
      tab: "build",
      anchor: "cv-sec-skills"
    },
    "dup-course": {
      tab: "build",
      anchor: "cv-sec-courses"
    },
    "dup-cert": {
      tab: "build",
      anchor: "cv-sec-certs"
    },
    "dup-proj": {
      tab: "build",
      anchor: "cv-sec-projects"
    },
    "dup-exp": {
      tab: "build",
      anchor: "cv-sec-experience"
    },
    "weak-summary": {
      tab: "build",
      anchor: "cv-sec-identity"
    },
    "weak-bullet": {
      tab: "build",
      anchor: "cv-sec-experience"
    },
    "skill-evidence": {
      tab: "build",
      anchor: "cv-sec-skills"
    }
  };
  function _cvFactsForPrompt(cv) {
    var lines = [];
    var add = function add(k, v) {
      if (v && v.trim()) lines.push("".concat(k, ": ").concat(v.trim()));
    };
    add("\u0627\u0644\u0627\u0633\u0645", cv.fullName);
    add("\u0627\u0644\u0645\u0633\u0645\u0651\u0649", cv.headline);
    add("\u0627\u0644\u0648\u0638\u064A\u0641\u0629 \u0627\u0644\u0645\u0633\u062A\u0647\u062F\u0641\u0629", cv.targetRole);
    add("\u0627\u0644\u0645\u0644\u062E\u0635", cv.summary);
    add("\u0627\u0644\u0628\u0631\u064A\u062F", cv.email);
    add("\u0627\u0644\u0647\u0627\u062A\u0641", cv.phone);
    add("\u0627\u0644\u0645\u062F\u064A\u0646\u0629", cv.city);
    add("\u0627\u0644\u062F\u0648\u0644\u0629", cv.country);
    add("\u0627\u0644\u062C\u0646\u0633\u064A\u0629", cv.nationality);
    add("\u0627\u0644\u0625\u0642\u0627\u0645\u0629", cv.visa);
    add("\u0627\u0644\u0645\u0647\u0627\u0631\u0627\u062A", _skillsNamesString(cv.skillsList, cv.skills));
    add("\u0627\u0644\u062A\u0637\u0648\u0639", cv.volunteer);
    add("\u0627\u0644\u062E\u062F\u0645\u0629 \u0627\u0644\u0648\u0637\u0646\u064A\u0629", cv.military);
    add("\u0641\u062A\u0631\u0629 \u0645\u0647\u0646\u064A\u0629", cv.careerBreak);
    cv.experiences.filter(function (e) {
      return e.title.trim() || e.company.trim();
    }).forEach(function (e, i) {
      lines.push("\u062E\u0628\u0631\u0629 ".concat(i + 1, ": ").concat(e.title, " \u2014 ").concat(e.company, " (").concat(e.start || "?", "\u2013").concat(e.current ? "\u062D\u062A\u0649 \u0627\u0644\u0622\u0646" : e.end || "?", ") ").concat(e.city, " ").concat(e.employmentType || "", "\n").concat(e.bullets));
    });
    cv.education.filter(function (e) {
      return e.school.trim() || e.field.trim();
    }).forEach(function (e, i) {
      lines.push("\u062A\u0639\u0644\u064A\u0645 ".concat(i + 1, ": ").concat(_DEGREE_LABELS[e.degreeLevel].ar, " ").concat(e.field, " \u2014 ").concat(e.school, " ").concat(e.year, " ").concat(e.gpa ? "\u0645\u0639\u062F\u0644 ".concat(e.gpa, "/").concat(e.gpaScale) : "", " ").concat(e.honors));
    });
    cv.courses.filter(function (c) {
      return c.name.trim();
    }).forEach(function (c) {
      return lines.push("\u062F\u0648\u0631\u0629: ".concat(c.name, " \u2014 ").concat(c.issuer, " ").concat(c.year));
    });
    cv.certificates.filter(function (c) {
      return c.name.trim();
    }).forEach(function (c) {
      return lines.push("\u0634\u0647\u0627\u062F\u0629: ".concat(c.name, " \u2014 ").concat(c.issuer, " ").concat(c.year));
    });
    cv.projects.filter(function (p) {
      return p.name.trim();
    }).forEach(function (p) {
      return lines.push("\u0645\u0634\u0631\u0648\u0639: ".concat(p.name, " \u2014 ").concat(p.role, " ").concat(p.year, " ").concat(p.detail));
    });
    cv.languages.filter(function (l) {
      return l.name.trim();
    }).forEach(function (l) {
      return lines.push("\u0644\u063A\u0629: ".concat(l.name, " (").concat(l.level, ")"));
    });
    cv.achievements.filter(function (a) {
      return a.title.trim();
    }).forEach(function (a) {
      return lines.push("\u0625\u0646\u062C\u0627\u0632: ".concat(a.title, " \u2014 ").concat(a.org, " ").concat(a.year));
    });
    cv.publications.filter(function (p) {
      return p.title.trim();
    }).forEach(function (p) {
      return lines.push("\u0646\u0634\u0631: ".concat(p.title, " \u2014 ").concat(p.venue, " ").concat(p.year));
    });
    return lines.join("\n") || "\u0644\u0627 \u062A\u0648\u062C\u062F \u0628\u064A\u0627\u0646\u0627\u062A \u0645\u0624\u0643\u062F\u0629 \u0628\u0639\u062F.";
  }
  var _CV_PATCH_SCHEMA = "\u0623\u0631\u062C\u0639 JSON \u0641\u0642\u0637. \u0627\u0644\u062D\u0642\u0648\u0644 \u0627\u0644\u0645\u0633\u0645\u0648\u062D\u0629 \u0641\u064A patch (Partial CvData) \u2014 \u0644\u0627 \u062A\u0636\u0641 \u063A\u064A\u0631\u0647\u0627:\nfullName, headline, summary, targetRole, email, phone, city, country, linkedin, portfolio, github,\nnationality, dob, age, gender, marital, visa, license, notice, availability, skills, military, volunteer, references, persona,\nexperiences[{id,title,company,city,start,end,current,bullets,employmentType}],\neducation[{id,school,degreeLevel,field,gpa,gpaScale,year,honors,showGpa}],\ncourses[{id,name,issuer,year,hours,accredited,gained,providerType}],\ncertificates[{id,name,issuer,year,idNumber,expires,url,status}],\nlanguages[{id,name,level}],\nprojects[{id,name,role,year,detail,link}],\nachievements[{id,title,org,year,detail}],\npublications[{id,title,venue,year,doi}],\ncustomSections[{id,title,body}].\ndegreeLevel \u0623\u062D\u062F: high_school|diploma|bachelor|master|phd|board|other.\ngpaScale \u0623\u062D\u062F: 4|5|100.\npersona \u0623\u062D\u062F: student|graduate|employee|switcher|freelancer|manager|specialist|no_experience.\n\u0644\u0627 \u062A\u0636\u0639 \u0635\u0648\u0631\u0629 \u0648\u0644\u0627 wizardDone \u0648\u0644\u0627 coverLetter \u0648\u0644\u0627 jobPosting \u0641\u064A \u0627\u0644\u0627\u0633\u062A\u062E\u0631\u0627\u062C \u0625\u0644\u0627 \u0625\u0646 \u0637\u064F\u0644\u0628 \u0630\u0644\u0643.";
  var LIST_FACTORIES = {
    experiences: _emptyExperience,
    education: _emptyEducation,
    courses: _emptyCourse,
    certificates: _emptyCertificate,
    languages: _emptyLanguage,
    projects: _emptyProject,
    achievements: _emptyAchievement,
    publications: _emptyPublication,
    customSections: _emptyCustomSection
  };
  function isBlankExperience(e) {
    return !e.title.trim() && !e.company.trim() && !e.bullets.trim();
  }
  function isBlankEducation(e) {
    return !e.school.trim() && !e.field.trim();
  }
  function isBlankCourse(e) {
    return !e.name.trim();
  }
  function isBlankCertificate(e) {
    return !e.name.trim();
  }
  function isBlankLanguage(e) {
    return !e.name.trim();
  }
  function isBlankProject(e) {
    return !e.name.trim();
  }
  function isBlankAchievement(e) {
    return !e.title.trim();
  }
  function isBlankPublication(e) {
    return !e.title.trim();
  }
  function isBlankCustom(e) {
    return !e.title.trim() && !e.body.trim();
  }
  var BLANK = {
    experiences: isBlankExperience,
    education: isBlankEducation,
    courses: isBlankCourse,
    certificates: isBlankCertificate,
    languages: isBlankLanguage,
    projects: isBlankProject,
    achievements: isBlankAchievement,
    publications: isBlankPublication,
    customSections: isBlankCustom
  };
  var SAME = {
    experiences: function experiences(a, b) {
      return a.title.trim().toLowerCase() === b.title.trim().toLowerCase() && a.company.trim().toLowerCase() === b.company.trim().toLowerCase() && Boolean(a.title.trim() || a.company.trim());
    },
    education: function education(a, b) {
      return a.school.trim().toLowerCase() === b.school.trim().toLowerCase() && a.field.trim().toLowerCase() === b.field.trim().toLowerCase();
    },
    languages: function languages(a, b) {
      return a.name.trim().toLowerCase() === b.name.trim().toLowerCase();
    },
    courses: function courses(a, b) {
      return a.name.trim().toLowerCase() === b.name.trim().toLowerCase() && a.issuer.trim().toLowerCase() === b.issuer.trim().toLowerCase();
    },
    certificates: function certificates(a, b) {
      return a.name.trim().toLowerCase() === b.name.trim().toLowerCase();
    },
    projects: function projects(a, b) {
      return a.name.trim().toLowerCase() === b.name.trim().toLowerCase();
    },
    achievements: function achievements(a, b) {
      return a.title.trim().toLowerCase() === b.title.trim().toLowerCase();
    },
    publications: function publications(a, b) {
      return a.title.trim().toLowerCase() === b.title.trim().toLowerCase();
    },
    customSections: function customSections(a, b) {
      return a.title.trim().toLowerCase() === b.title.trim().toLowerCase();
    }
  };
  function mergeList(key, current, incoming) {
    if (!Array.isArray(incoming)) return current;
    var factory = LIST_FACTORIES[key];
    var isBlank = BLANK[key];
    var same = SAME[key];
    var incomingItems = incoming.map(function (raw) {
      var base = factory();
      if (!raw || _typeof(raw) !== "object") return base;
      var next = __spreadProps(__spreadValues(__spreadValues({}, base), raw), {
        id: String(raw.id || _uid())
      });
      if (key === "education") {
        var lvl = next.degreeLevel;
        if (!_DEGREE_LABELS[lvl]) next.degreeLevel = "bachelor";
        if (!["4", "5", "100"].includes(String(next.gpaScale))) next.gpaScale = "5";
        next.gpa = next.gpa != null ? String(next.gpa) : "";
        next.showGpa = next.showGpa !== false;
      }
      if (key === "experiences") {
        next.current = Boolean(next.current);
        next.bullets = typeof next.bullets === "string" ? next.bullets : Array.isArray(next.bullets) ? next.bullets.join("\n") : "";
      }
      if (key === "courses" && next.accredited && !["yes", "no", "internal", ""].includes(next.accredited)) next.accredited = "";
      return next;
    }).filter(function (row) {
      return !isBlank(row);
    });
    if (!incomingItems.length) return current;
    var kept = current.filter(function (row) {
      return !isBlank(row);
    });
    var out = _toConsumableArray(kept);
    var _iterator5 = _createForOfIteratorHelper(incomingItems),
      _step5;
    try {
      var _loop2 = function _loop2() {
        var item = _step5.value;
        if (same && out.some(function (x) {
          return same(x, item);
        })) return 1; // continue
        out.push(item);
      };
      for (_iterator5.s(); !(_step5 = _iterator5.n()).done;) {
        if (_loop2()) continue;
      }
    } catch (err) {
      _iterator5.e(err);
    } finally {
      _iterator5.f();
    }
    return out.length ? out : current;
  }
  var SCALAR_KEYS = ["fullName", "headline", "summary", "targetRole", "jobPosting", "email", "phone", "city", "country", "linkedin", "portfolio", "github", "nationality", "dob", "age", "gender", "marital", "visa", "license", "notice", "availability", "military", "volunteer", "references", "coverLetter", "linkedinAbout", "careerBreak"];
  function _mergeCvPatch(base, patch) {
    if (!patch || _typeof(patch) !== "object") return base;
    var next = __spreadValues({}, base);
    var _iterator6 = _createForOfIteratorHelper(SCALAR_KEYS),
      _step6;
    try {
      for (_iterator6.s(); !(_step6 = _iterator6.n()).done;) {
        var k = _step6.value;
        var v = patch[k];
        if (typeof v === "string" && v.trim()) next[k] = v.trim();
      }
    } catch (err) {
      _iterator6.e(err);
    } finally {
      _iterator6.f();
    }
    if (typeof patch.skills === "string" && patch.skills.trim()) {
      var bits = String(patch.skills).split(/[,،\n]/).map(function (s) {
        return s.trim();
      }).filter(Boolean);
      next.skills = bits.reduce(function (acc, k) {
        return _appendSkill(acc, k);
      }, next.skills);
    }
    var persona = patch.persona;
    if (typeof persona === "string" && _PERSONAS.some(function (p) {
      return p.id === persona;
    })) next.persona = persona;
    var lang = patch.lang;
    if (lang === "ar" || lang === "en") next.lang = lang;
    var market = patch.market;
    if (market === "gulf" || market === "ats" || market === "jadarat" || market === "creative") next.market = market;
    next.experiences = mergeList("experiences", next.experiences, patch.experiences);
    next.education = mergeList("education", next.education, patch.education);
    next.courses = mergeList("courses", next.courses, patch.courses);
    next.certificates = mergeList("certificates", next.certificates, patch.certificates);
    next.languages = mergeList("languages", next.languages, patch.languages);
    next.projects = mergeList("projects", next.projects, patch.projects);
    next.achievements = mergeList("achievements", next.achievements, patch.achievements);
    next.publications = mergeList("publications", next.publications, patch.publications);
    next.customSections = mergeList("customSections", next.customSections, patch.customSections);
    return next;
  }
  function _patchPreviewLines(patch) {
    var lines = [];
    var p = patch;
    var push = function push(key, value) {
      var text = String(value != null ? value : "").trim();
      if (text && text !== "\u2014") lines.push({
        key: key,
        value: text
      });
    };
    push("cv.line.name", p.fullName);
    push("cv.line.headline", p.headline);
    if (p.summary) push("cv.line.summary", String(p.summary).slice(0, 140));
    if (p.email || p.phone) push("cv.line.contact", [p.email, p.phone].filter(Boolean).join(" \xB7 "));
    push("cv.line.city", p.city);
    push("cv.line.skills", p.skills);
    if (Array.isArray(p.experiences)) {
      p.experiences.forEach(function (e) {
        return push("cv.line.exp", [e == null ? void 0 : e.title, e == null ? void 0 : e.company].filter(Boolean).join(" \u2014 "));
      });
    }
    if (Array.isArray(p.education)) {
      p.education.forEach(function (e) {
        return push("cv.line.edu", [e == null ? void 0 : e.field, e == null ? void 0 : e.school].filter(Boolean).join(" \u2014 "));
      });
    }
    if (Array.isArray(p.courses)) p.courses.forEach(function (e) {
      return push("cv.line.course", e == null ? void 0 : e.name);
    });
    if (Array.isArray(p.certificates)) p.certificates.forEach(function (e) {
      return push("cv.line.cert", e == null ? void 0 : e.name);
    });
    if (Array.isArray(p.projects)) p.projects.forEach(function (e) {
      return push("cv.line.project", e == null ? void 0 : e.name);
    });
    if (Array.isArray(p.languages)) p.languages.forEach(function (e) {
      return push("cv.line.lang", e == null ? void 0 : e.name);
    });
    return lines.slice(0, 12);
  }

  // ../naje-qv/src/lib/cvExport.ts
  var import_jspdf = __require("jspdf");
  function fileSlug(s) {
    var max = arguments.length > 1 && arguments[1] !== undefined ? arguments[1] : 40;
    return (s || "").trim().replace(/\s+/g, "_").replace(/(?:[\0-,\.\/:-@\[-\^`\{-\xA9\xAB-\xB1\xB4\xB6-\xB8\xBB\xBF\xD7\xF7\u02C2-\u02C5\u02D2-\u02DF\u02E5-\u02EB\u02ED\u02EF-\u036F\u0375\u0378\u0379\u037E\u0380-\u0385\u0387\u038B\u038D\u03A2\u03F6\u0482-\u0489\u0530\u0557\u055A-\u055F\u0589\u058A\u058D-\u05CF\u05EB-\u05EE\u05F3-\u061F\u064B-\u065F\u066A-\u066D\u0670\u06D4\u06D6-\u06E4\u06E7-\u06ED\u06FD\u06FE\u0700-\u070F\u0711\u0730-\u074C\u07A6-\u07B0\u07B2-\u07BF\u07EB-\u07F3\u07F6-\u07F9\u07FB-\u07FF\u0816-\u0819\u081B-\u0823\u0825-\u0827\u0829-\u083F\u0859-\u085F\u086B-\u086F\u0888\u0890-\u089F\u08CA-\u0903\u093A-\u093C\u093E-\u094F\u0951-\u0957\u0962-\u0965\u0970\u0981-\u0984\u098D\u098E\u0991\u0992\u09A9\u09B1\u09B3-\u09B5\u09BA-\u09BC\u09BE-\u09CD\u09CF-\u09DB\u09DE\u09E2-\u09E5\u09F2\u09F3\u09FA\u09FB\u09FD-\u0A04\u0A0B-\u0A0E\u0A11\u0A12\u0A29\u0A31\u0A34\u0A37\u0A3A-\u0A58\u0A5D\u0A5F-\u0A65\u0A70\u0A71\u0A75-\u0A84\u0A8E\u0A92\u0AA9\u0AB1\u0AB4\u0ABA-\u0ABC\u0ABE-\u0ACF\u0AD1-\u0ADF\u0AE2-\u0AE5\u0AF0-\u0AF8\u0AFA-\u0B04\u0B0D\u0B0E\u0B11\u0B12\u0B29\u0B31\u0B34\u0B3A-\u0B3C\u0B3E-\u0B5B\u0B5E\u0B62-\u0B65\u0B70\u0B78-\u0B82\u0B84\u0B8B-\u0B8D\u0B91\u0B96-\u0B98\u0B9B\u0B9D\u0BA0-\u0BA2\u0BA5-\u0BA7\u0BAB-\u0BAD\u0BBA-\u0BCF\u0BD1-\u0BE5\u0BF3-\u0C04\u0C0D\u0C11\u0C29\u0C3A-\u0C3C\u0C3E-\u0C57\u0C5B\u0C5E\u0C5F\u0C62-\u0C65\u0C70-\u0C77\u0C7F\u0C81-\u0C84\u0C8D\u0C91\u0CA9\u0CB4\u0CBA-\u0CBC\u0CBE-\u0CDB\u0CDF\u0CE2-\u0CE5\u0CF0\u0CF3-\u0D03\u0D0D\u0D11\u0D3B\u0D3C\u0D3E-\u0D4D\u0D4F-\u0D53\u0D57\u0D62-\u0D65\u0D79\u0D80-\u0D84\u0D97-\u0D99\u0DB2\u0DBC\u0DBE\u0DBF\u0DC7-\u0DE5\u0DF0-\u0E00\u0E31\u0E34-\u0E3F\u0E47-\u0E4F\u0E5A-\u0E80\u0E83\u0E85\u0E8B\u0EA4\u0EA6\u0EB1\u0EB4-\u0EBC\u0EBE\u0EBF\u0EC5\u0EC7-\u0ECF\u0EDA\u0EDB\u0EE0-\u0EFF\u0F01-\u0F1F\u0F34-\u0F3F\u0F48\u0F6D-\u0F87\u0F8D-\u0FFF\u102B-\u103E\u104A-\u104F\u1056-\u1059\u105E-\u1060\u1062-\u1064\u1067-\u106D\u1071-\u1074\u1082-\u108D\u108F\u109A-\u109F\u10C6\u10C8-\u10CC\u10CE\u10CF\u10FB\u1249\u124E\u124F\u1257\u1259\u125E\u125F\u1289\u128E\u128F\u12B1\u12B6\u12B7\u12BF\u12C1\u12C6\u12C7\u12D7\u1311\u1316\u1317\u135B-\u1368\u137D-\u137F\u1390-\u139F\u13F6\u13F7\u13FE-\u1400\u166D\u166E\u1680\u169B-\u169F\u16EB-\u16ED\u16F9-\u16FF\u1712-\u171E\u1732-\u173F\u1752-\u175F\u176D\u1771-\u177F\u17B4-\u17D6\u17D8-\u17DB\u17DD-\u17DF\u17EA-\u17EF\u17FA-\u180F\u181A-\u181F\u1879-\u187F\u1885\u1886\u18A9\u18AB-\u18AF\u18F6-\u18FF\u191F-\u1945\u196E\u196F\u1975-\u197F\u19AC-\u19AF\u19CA-\u19CF\u19DB-\u19FF\u1A17-\u1A1F\u1A55-\u1A7F\u1A8A-\u1A8F\u1A9A-\u1AA6\u1AA8-\u1B04\u1B34-\u1B44\u1B4D-\u1B4F\u1B5A-\u1B82\u1BA1-\u1BAD\u1BE6-\u1BFF\u1C24-\u1C3F\u1C4A-\u1C4C\u1C7E\u1C7F\u1C8B-\u1C8F\u1CBB\u1CBC\u1CC0-\u1CE8\u1CED\u1CF4\u1CF7-\u1CF9\u1CFB-\u1CFF\u1DC0-\u1DFF\u1F16\u1F17\u1F1E\u1F1F\u1F46\u1F47\u1F4E\u1F4F\u1F58\u1F5A\u1F5C\u1F5E\u1F7E\u1F7F\u1FB5\u1FBD\u1FBF-\u1FC1\u1FC5\u1FCD-\u1FCF\u1FD4\u1FD5\u1FDC-\u1FDF\u1FED-\u1FF1\u1FF5\u1FFD-\u206F\u2072\u2073\u207A-\u207E\u208A-\u208E\u20A0-\u2101\u2103-\u2106\u2108\u2109\u2114\u2116-\u2118\u211E-\u2123\u2125\u2127\u2129\u212E\u213A\u213B\u2140-\u2144\u214A-\u214D\u214F\u218A-\u245F\u249C-\u24E9\u2500-\u2775\u2794-\u2BFF\u2CE5-\u2CEA\u2CEF-\u2CF1\u2CF4-\u2CFC\u2CFE\u2CFF\u2D26\u2D28-\u2D2C\u2D2E\u2D2F\u2D68-\u2D6E\u2D70-\u2D7F\u2D97-\u2D9F\u2DA7\u2DAF\u2DB7\u2DBF\u2DC7\u2DCF\u2DD7\u2DDF-\u2E2E\u2E30-\u3004\u3008-\u3020\u302A-\u3030\u3036\u3037\u303D-\u3040\u3097-\u309C\u30A0\u30FB\u3100-\u3104\u3130\u318F-\u3191\u3196-\u319F\u31C0-\u31EF\u3200-\u321F\u322A-\u3247\u3250\u3260-\u327F\u328A-\u32B0\u32C0-\u33FF\u4DC0-\u4DFF\uA48D-\uA4CF\uA4FE\uA4FF\uA60D-\uA60F\uA62C-\uA63F\uA66F-\uA67E\uA69E\uA69F\uA6F0-\uA716\uA720\uA721\uA789\uA78A\uA7DE-\uA7E1\uA7E3-\uA7F0\uA802\uA806\uA80B\uA823-\uA82F\uA836-\uA83F\uA874-\uA881\uA8B4-\uA8CF\uA8DA-\uA8F1\uA8F8-\uA8FA\uA8FC\uA8FF\uA926-\uA92F\uA947-\uA95F\uA97D-\uA983\uA9B3-\uA9CE\uA9DA-\uA9DF\uA9E5\uA9FF\uAA29-\uAA3F\uAA43\uAA4C-\uAA4F\uAA5A-\uAA5F\uAA77-\uAA79\uAA7B-\uAA7D\uAAB0\uAAB2-\uAAB4\uAAB7\uAAB8\uAABE\uAABF\uAAC1\uAAC3-\uAADA\uAADE\uAADF\uAAEB-\uAAF1\uAAF5-\uAB00\uAB07\uAB08\uAB0F\uAB10\uAB17-\uAB1F\uAB27\uAB2F\uAB5B\uAB6A\uAB6B\uAB6E\uAB6F\uABE3-\uABEF\uABFA-\uABFF\uD7A4-\uD7AF\uD7C7-\uD7CA\uD7FC-\uD7FF\uE000-\uF8FF\uFA6E\uFA6F\uFADA-\uFAFF\uFB07-\uFB12\uFB18-\uFB1C\uFB1E\uFB29\uFB37\uFB3D\uFB3F\uFB42\uFB45\uFBB2-\uFBD2\uFD3E-\uFD4F\uFD90\uFD91\uFDC8-\uFDEF\uFDFC-\uFE6F\uFE75\uFEFD-\uFF0F\uFF1A-\uFF20\uFF3B-\uFF40\uFF5B-\uFF65\uFFBF-\uFFC1\uFFC8\uFFC9\uFFD0\uFFD1\uFFD8\uFFD9\uFFDD-\uFFFF]|\uD800[\uDC0C\uDC27\uDC3B\uDC3E\uDC4E\uDC4F\uDC5E-\uDC7F\uDCFB-\uDD06\uDD34-\uDD3F\uDD79-\uDD89\uDD8C-\uDE7F\uDE9D-\uDE9F\uDED1-\uDEE0\uDEFC-\uDEFF\uDF24-\uDF2C\uDF4B-\uDF4F\uDF76-\uDF7F\uDF9E\uDF9F\uDFC4-\uDFC7\uDFD0\uDFD6-\uDFFF]|\uD801[\uDC9E\uDC9F\uDCAA-\uDCAF\uDCD4-\uDCD7\uDCFC-\uDCFF\uDD28-\uDD2F\uDD64-\uDD6F\uDD7B\uDD8B\uDD93\uDD96\uDDA2\uDDB2\uDDBA\uDDBD-\uDDBF\uDDF4-\uDDFF\uDF37-\uDF3F\uDF56-\uDF5F\uDF68-\uDF7F\uDF86\uDFB1\uDFC0-\uDFFF]|\uD802[\uDC06\uDC07\uDC09\uDC36\uDC39-\uDC3B\uDC3D\uDC3E\uDC56\uDC57\uDC77\uDC78\uDC9F-\uDCA6\uDCB0-\uDCDF\uDCF3\uDCF6-\uDCFA\uDD1C-\uDD1F\uDD3A-\uDD3F\uDD5A-\uDD7F\uDDB8-\uDDBB\uDDD0\uDDD1\uDE01-\uDE0F\uDE14\uDE18\uDE36-\uDE3F\uDE49-\uDE5F\uDE7F\uDEA0-\uDEBF\uDEC8\uDEE5-\uDEEA\uDEF0-\uDEFF\uDF36-\uDF3F\uDF56\uDF57\uDF73-\uDF77\uDF92-\uDFA8\uDFB0-\uDFFF]|\uD803[\uDC49-\uDC7F\uDCB3-\uDCBF\uDCF3-\uDCF9\uDD24-\uDD2F\uDD3A-\uDD3F\uDD66-\uDD6E\uDD86-\uDE5F\uDE7F\uDEAA-\uDEAF\uDEB2-\uDEC1\uDEC8-\uDED8\uDEEF-\uDEFF\uDF28-\uDF2F\uDF46-\uDF50\uDF55-\uDF6F\uDF82-\uDFAF\uDFCC-\uDFDF\uDFF7-\uDFFF]|\uD804[\uDC00-\uDC02\uDC38-\uDC51\uDC70\uDC73\uDC74\uDC76-\uDC82\uDCB0-\uDCCF\uDCE9-\uDCEF\uDCFA-\uDD02\uDD27-\uDD35\uDD40-\uDD43\uDD45\uDD46\uDD48-\uDD4F\uDD73-\uDD75\uDD77-\uDD82\uDDB3-\uDDC0\uDDC5-\uDDCF\uDDDB\uDDDD-\uDDE0\uDDF5-\uDDFF\uDE12\uDE2C-\uDE3E\uDE41-\uDE7F\uDE87\uDE89\uDE8E\uDE9E\uDEA9-\uDEAF\uDEDF-\uDEEF\uDEFA-\uDF04\uDF0D\uDF0E\uDF11\uDF12\uDF29\uDF31\uDF34\uDF3A-\uDF3C\uDF3E-\uDF4F\uDF51-\uDF5C\uDF62-\uDF7F\uDF8A\uDF8C\uDF8D\uDF8F\uDFB6\uDFB8-\uDFD0\uDFD2\uDFD4-\uDFFF]|\uD805[\uDC35-\uDC46\uDC4B-\uDC4F\uDC5A-\uDC5E\uDC62-\uDC7F\uDCB0-\uDCC3\uDCC6\uDCC8-\uDCCF\uDCDA-\uDD7F\uDDAF-\uDDD7\uDDDC-\uDDFF\uDE30-\uDE43\uDE45-\uDE4F\uDE5A-\uDE7F\uDEAB-\uDEB7\uDEB9-\uDEBF\uDECA-\uDECF\uDEE4-\uDEFF\uDF1B-\uDF2F\uDF3C-\uDF3F\uDF47-\uDFFF]|\uD806[\uDC2C-\uDC9F\uDCF3-\uDCFE\uDD07\uDD08\uDD0A\uDD0B\uDD14\uDD17\uDD30-\uDD3E\uDD40\uDD42-\uDD4F\uDD5A-\uDD9F\uDDA8\uDDA9\uDDD1-\uDDE0\uDDE2\uDDE4-\uDDFF\uDE01-\uDE0A\uDE33-\uDE39\uDE3B-\uDE4F\uDE51-\uDE5B\uDE8A-\uDE9C\uDE9E-\uDEAF\uDEF9-\uDF09\uDF0B-\uDFBF\uDFE1-\uDFEF\uDFFA-\uDFFF]|\uD807[\uDC09\uDC2F-\uDC3F\uDC41-\uDC4F\uDC6D-\uDC71\uDC90-\uDCFF\uDD07\uDD0A\uDD31-\uDD45\uDD47-\uDD4F\uDD5A-\uDD5F\uDD66\uDD69\uDD8A-\uDD97\uDD99-\uDD9F\uDDAA-\uDDAF\uDDDC-\uDDDF\uDDEA-\uDDF0\uDDF2-\uDEDF\uDEF3-\uDF01\uDF03\uDF11\uDF34-\uDF4F\uDF5A-\uDFAF\uDFB1-\uDFBF\uDFD5-\uDFFF]|\uD808[\uDF9A-\uDFFF]|\uD809[\uDC70-\uDC74\uDD44-\uDD4F\uDE87-\uDFFF]|[\uD80A\uD812-\uD817\uD819\uD825-\uD82A\uD82D\uD82E\uD830-\uD832\uD836\uD83D\uD83F\uD87C\uD87D\uD87F\uD88E-\uD8B3\uD8C0-\uDBFF][\uDC00-\uDFFF]|\uD80B[\uDC00-\uDF8F\uDFF1-\uDFFF]|\uD80D[\uDC30-\uDC40\uDC47-\uDC5F]|\uD810[\uDFFB-\uDFFF]|\uD811[\uDE47-\uDFFF]|\uD818[\uDC00-\uDCFF\uDD1E-\uDD2F\uDD3A-\uDFFF]|\uD81A[\uDE39-\uDE3F\uDE5F\uDE6A-\uDE6F\uDEBF\uDECA-\uDECF\uDEEE-\uDEFF\uDF30-\uDF3F\uDF44-\uDF4F\uDF5A\uDF62\uDF78-\uDF7C\uDF90-\uDFFF]|\uD81B[\uDC00-\uDD3F\uDD6D-\uDD6F\uDD7A-\uDE3F\uDE97-\uDE9F\uDEB9\uDEBA\uDED4-\uDEFF\uDF4B-\uDF4F\uDF51-\uDF92\uDFA0-\uDFDF\uDFE2\uDFE4-\uDFF1\uDFF7-\uDFFF]|\uD823[\uDCDB-\uDCFE\uDD21-\uDD7F\uDDF3-\uDDFF]|\uD824[\uDD92-\uDD9F\uDDD3-\uDFFF]|\uD82B[\uDC00-\uDFEF\uDFF4\uDFFC\uDFFF]|\uD82C[\uDD29-\uDD31\uDD33-\uDD4F\uDD53\uDD54\uDD56-\uDD63\uDD69-\uDD6F\uDEFC-\uDFFF]|\uD82F[\uDC6B-\uDC6F\uDC7D-\uDC7F\uDC89-\uDC8F\uDC9A-\uDFFF]|\uD833[\uDC00-\uDCEF\uDCFA-\uDFFF]|\uD834[\uDC00-\uDEBF\uDED4-\uDEDF\uDEF4-\uDF5F\uDF79-\uDFFF]|\uD835[\uDC55\uDC9D\uDCA0\uDCA1\uDCA3\uDCA4\uDCA7\uDCA8\uDCAD\uDCBA\uDCBC\uDCC4\uDD06\uDD0B\uDD0C\uDD15\uDD1D\uDD3A\uDD3F\uDD45\uDD47-\uDD49\uDD51\uDEA7\uDEC1\uDEDB\uDEFB\uDF15\uDF35\uDF4F\uDF6F\uDF89\uDFA9\uDFC3\uDFCC\uDFCD]|\uD837[\uDC00-\uDEFF\uDF82-\uDF8F\uDF97-\uDFCC]|\uD838[\uDC00-\uDC2F\uDC6E-\uDCFF\uDD2D-\uDD36\uDD3E\uDD3F\uDD4A-\uDD4D\uDD4F-\uDE8F\uDEAE-\uDEBF\uDEEC-\uDEEF\uDEFA-\uDFFF]|\uD839[\uDC00-\uDCCF\uDCEC-\uDCEF\uDCFA-\uDDCF\uDDEE\uDDEF\uDDFB-\uDEBF\uDEDF\uDEE3\uDEE6\uDEEE\uDEEF\uDEF5-\uDEFD\uDF00-\uDFDF\uDFE7\uDFEC\uDFEF\uDFFF]|\uD83A[\uDCC5\uDCC6\uDCD0-\uDCFF\uDD44-\uDD4A\uDD4C-\uDD4F\uDD5A-\uDFFF]|\uD83B[\uDC00-\uDC70\uDCAC\uDCB0\uDCB5-\uDD00\uDD2E\uDD3E-\uDDFF\uDE04\uDE20\uDE23\uDE25\uDE26\uDE28\uDE33\uDE38\uDE3A\uDE3C-\uDE41\uDE43-\uDE46\uDE48\uDE4A\uDE4C\uDE50\uDE53\uDE55\uDE56\uDE58\uDE5A\uDE5C\uDE5E\uDE60\uDE63\uDE65\uDE66\uDE6B\uDE73\uDE78\uDE7D\uDE7F\uDE8A\uDE9C-\uDEA0\uDEA4\uDEAA\uDEBC-\uDFFF]|\uD83C[\uDC00-\uDCFF\uDD0D-\uDFFF]|\uD83E[\uDC00-\uDFEF\uDFFA-\uDFFF]|\uD869[\uDEE0-\uDEFF]|\uD86E\uDC1F|\uD873[\uDEAE\uDEAF]|\uD87A[\uDFE1-\uDFEF]|\uD87B[\uDE5E-\uDFFF]|\uD87E[\uDE1E-\uDFFF]|\uD884[\uDF4B-\uDF4F]|\uD88D[\uDC7A-\uDFFF]|\uD8BF[\uDC40-\uDFFF]|[\uD800-\uDBFF](?![\uDC00-\uDFFF])|(?:[^\uD800-\uDBFF]|^)[\uDC00-\uDFFF])+/g, "").slice(0, max);
  }
  function _fileBase(cv) {
    var name = fileSlug(cv.fullName || "CV", 40) || "CV";
    var role = fileSlug(cv.targetRole || cv.headline, 32);
    return role ? "".concat(name, "_").concat(role) : name;
  }
  function esc(s) {
    return s.replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;");
  }
  function _cvToHtml(cv) {
    var ar = cv.lang === "ar";
    var dir = ar ? "rtl" : "ltr";
    var h = function h(t, body) {
      return body.trim() ? "<h2 style=\"font-size:13px;letter-spacing:.12em;border-bottom:1px solid #ccc;padding-bottom:4px;margin:16px 0 8px\">".concat(esc(t), "</h2>").concat(body) : "";
    };
    var exp = cv.experiences.filter(function (e) {
      return e.title || e.company;
    }).map(function (e) {
      var lis = _bulletsOf(e.bullets).map(function (b) {
        return "<li>".concat(esc(b), "</li>");
      }).join("");
      var type = e.employmentType ? " \xB7 ".concat(esc(_employmentLabel(e.employmentType, cv.lang))) : "";
      return "<p><b>".concat(esc(e.title), "</b> \u2014 ").concat(esc(e.company)).concat(type, " <span style=\"color:#555\">").concat(esc(_rangeLabel(e.start, e.end, e.current, cv.lang)), "</span></p>").concat(lis ? "<ul>".concat(lis, "</ul>") : "");
    }).join("");
    var gapNote = cv.careerBreak && cv.careerBreak !== "\u0623\u0641\u0636\u0644 \u0639\u062F\u0645 \u0627\u0644\u0634\u0631\u062D" ? "<p style=\"color:#555;font-size:12px\">".concat(ar ? "\u0641\u062A\u0631\u0629: " : "Note: ").concat(esc(cv.careerBreak), "</p>") : "";
    var edu = cv.education.filter(function (e) {
      return e.school || e.field;
    }).map(function (e) {
      var gpa = e.gpa && e.showGpa !== false ? " \xB7 GPA ".concat(esc(e.gpa), "/").concat(e.gpaScale) : "";
      return "<p><b>".concat(esc(_DEGREE_LABELS[e.degreeLevel][cv.lang]), " ").concat(esc(e.field), "</b><br/>").concat(esc(e.school)).concat(e.year ? " \xB7 ".concat(esc(e.year)) : "").concat(gpa).concat(e.honors ? " \xB7 ".concat(esc(e.honors)) : "", "</p>");
    }).join("");
    var courses = cv.courses.filter(function (c) {
      return c.name;
    }).map(function (c) {
      var acc = c.accredited ? _ACCREDIT_LABELS[c.accredited][cv.lang] : "";
      return "<p><b>".concat(esc(c.name), "</b> \u2014 ").concat(esc(c.issuer), " ").concat(esc([c.year, acc, c.hours && "".concat(c.hours, "h")].filter(Boolean).join(" \xB7 ")), "<br/>").concat(esc(c.gained), "</p>");
    }).join("");
    var certs = cv.certificates.filter(function (c) {
      return c.name;
    }).map(function (c) {
      return "<p><b>".concat(esc(c.name), "</b> \u2014 ").concat(esc(c.issuer), " ").concat(esc(c.year), "</p>");
    }).join("");
    var langs = cv.languages.filter(function (l) {
      return l.name;
    }).map(function (l) {
      var _a;
      return "".concat(esc(l.name), " (").concat(esc(((_a = _LANG_LEVELS.find(function (x) {
        return x.id === l.level;
      })) == null ? void 0 : _a[cv.lang]) || l.level), ")");
    }).join(" \xB7 ");
    var skills = _skillsNamesString(cv.skillsList, cv.skills).split(/[,،\n]/).map(function (s) {
      return s.trim();
    }).filter(Boolean).map(esc).join(" \xB7 ");
    var projects = cv.projects.filter(function (p) {
      return p.name;
    }).map(function (p) {
      return "<p><b>".concat(esc(p.name), "</b>").concat(p.role ? " \u2014 ".concat(esc(p.role)) : "").concat(p.year ? " \xB7 ".concat(esc(p.year)) : "").concat(p.detail ? "<br/>".concat(esc(p.detail)) : "", "</p>");
    }).join("");
    var pubs = cv.publications.filter(function (p) {
      return p.title;
    }).map(function (p) {
      return "<p><b>".concat(esc(p.title), "</b>").concat(p.venue ? " \u2014 ".concat(esc(p.venue)) : "").concat(p.year ? " \xB7 ".concat(esc(p.year)) : "").concat(p.doi ? " \xB7 DOI ".concat(esc(p.doi)) : "", "</p>");
    }).join("");
    var ach = cv.achievements.filter(function (a) {
      return a.title;
    }).map(function (a) {
      return "<p><b>".concat(esc(a.title), "</b>").concat(a.org ? " \u2014 ".concat(esc(a.org)) : "").concat(a.year ? " \xB7 ".concat(esc(a.year)) : "").concat(a.detail ? " \xB7 ".concat(esc(a.detail)) : "", "</p>");
    }).join("");
    var custom = cv.customSections.filter(function (s) {
      return s.title.trim() || s.body.trim();
    }).map(function (s) {
      return h(s.title || (ar ? "\u0642\u0633\u0645 \u0625\u0636\u0627\u0641\u064A" : "Additional"), s.body ? "<p>".concat(esc(s.body), "</p>") : "");
    }).join("");
    var personal = [cv.nationality && "".concat(ar ? "\u0627\u0644\u062C\u0646\u0633\u064A\u0629" : "Nationality", ": ").concat(esc(cv.nationality)), cv.visa && "".concat(ar ? "\u0627\u0644\u0625\u0642\u0627\u0645\u0629" : "Visa", ": ").concat(esc(cv.visa)), cv.notice && "".concat(ar ? "\u0625\u0634\u0639\u0627\u0631" : "Notice", ": ").concat(esc(cv.notice)), cv.dob && "".concat(ar ? "\u0627\u0644\u0645\u064A\u0644\u0627\u062F" : "DOB", ": ").concat(esc(cv.dob)), cv.gender && "".concat(ar ? "\u0627\u0644\u062C\u0646\u0633" : "Gender", ": ").concat(esc(cv.gender))].filter(Boolean).join(" \xB7 ");
    var contact = [cv.city, cv.country, cv.phone, cv.email, cv.linkedin, cv.portfolio, cv.github].filter(function (x) {
      return Boolean(x);
    }).map(esc).join(" \xB7 ");
    return "<!DOCTYPE html><html lang=\"".concat(cv.lang, "\" dir=\"").concat(dir, "\"><head><meta charset=\"utf-8\"/><title>").concat(esc(cv.fullName || "CV By Naje"), "</title></head><body style=\"font-family:Cairo,Arial,Tahoma,sans-serif;color:#111;max-width:720px;margin:24px auto;line-height:1.45\">\n  <h1 style=\"margin:0;font-size:26px\">").concat(esc(cv.fullName || ""), "</h1>\n  <p style=\"margin:4px 0 8px;color:#6a5420;font-weight:700\">").concat(esc(cv.headline || ""), "</p>\n  <p style=\"font-size:12px;color:#444\">").concat(contact, "</p>\n  ").concat(h(ar ? "\u0627\u0644\u0645\u0644\u062E\u0635 \u0627\u0644\u0645\u0647\u0646\u064A" : "Professional Summary", cv.summary ? "<p>".concat(esc(cv.summary), "</p>") : ""), "\n  ").concat(h(ar ? "\u0646\u0628\u0630\u0629 \u0642\u0635\u064A\u0631\u0629" : "Short bio", cv.shortBio ? "<p>".concat(esc(cv.shortBio), "</p>") : ""), "\n  ").concat(cv.showPersonal ? h(ar ? "\u0628\u064A\u0627\u0646\u0627\u062A \u0634\u062E\u0635\u064A\u0629" : "Personal", personal ? "<p>".concat(personal, "</p>") : "") : "", "\n  ").concat(h(ar ? "\u0627\u0644\u062E\u0628\u0631\u0627\u062A \u0627\u0644\u0639\u0645\u0644\u064A\u0629" : "Work Experience", exp + gapNote), "\n  ").concat(h(ar ? "\u0627\u0644\u062A\u0639\u0644\u064A\u0645" : "Education", edu), "\n  ").concat(h(ar ? "\u0627\u0644\u0645\u0647\u0627\u0631\u0627\u062A" : "Skills", skills ? "<p>".concat(skills, "</p>") : ""), "\n  ").concat(h(ar ? "\u0627\u0644\u0645\u0634\u0627\u0631\u064A\u0639" : "Projects", projects), "\n  ").concat(h(ar ? "\u0627\u0644\u062F\u0648\u0631\u0627\u062A \u0627\u0644\u062A\u062F\u0631\u064A\u0628\u064A\u0629" : "Training", courses), "\n  ").concat(h(ar ? "\u0627\u0644\u0634\u0647\u0627\u062F\u0627\u062A" : "Certifications", certs), "\n  ").concat(h(ar ? "\u0627\u0644\u0644\u063A\u0627\u062A" : "Languages", langs ? "<p>".concat(langs, "</p>") : ""), "\n  ").concat(h(ar ? "\u0627\u0644\u0625\u0646\u062C\u0627\u0632\u0627\u062A" : "Achievements", ach), "\n  ").concat(h(ar ? "\u0627\u0644\u0623\u0628\u062D\u0627\u062B \u0648\u0627\u0644\u0645\u0646\u0634\u0648\u0631\u0627\u062A" : "Publications", pubs), "\n  ").concat(h(ar ? "\u0627\u0644\u062A\u0637\u0648\u0639" : "Volunteer", cv.volunteer ? "<p>".concat(esc(cv.volunteer), "</p>") : ""), "\n  ").concat(h(ar ? "\u0627\u0644\u062E\u062F\u0645\u0629 \u0627\u0644\u0648\u0637\u0646\u064A\u0629" : "National Service", cv.military ? "<p>".concat(esc(cv.military), "</p>") : ""), "\n  ").concat(custom, "\n  ").concat(h(ar ? "\u0627\u0644\u0645\u0631\u0627\u062C\u0639" : "References", cv.references ? "<p>".concat(esc(cv.references), "</p>") : ""), "\n  <p style=\"margin-top:28px;font-size:10px;color:#999\">CV By Naje \xB7 \u0633\u064A\u0631\u062A\u0643 \u0627\u0644\u0630\u0627\u062A\u064A\u0629 \u0628\u0648\u0627\u0633\u0637\u0629 \u0646\u0627\u062C\u064A</p>\n  </body></html>");
  }
  function _cvDocxXml(cv) {
    var _a;
    var rtl = cv.lang === "ar" ? "rtl" : "ltr";
    var paras = [];
    var p = function p(text) {
      var bold = arguments.length > 1 && arguments[1] !== undefined ? arguments[1] : false;
      var size = arguments.length > 2 && arguments[2] !== undefined ? arguments[2] : 22;
      paras.push("<w:p><w:pPr><w:bidi w:val=\"".concat(rtl === "rtl" ? "1" : "0", "\"/><w:jc w:val=\"").concat(rtl === "rtl" ? "right" : "left", "\"/></w:pPr><w:r><w:rPr><w:sz w:val=\"").concat(size, "\"/>").concat(bold ? "<w:b/>" : "", "<w:rtl w:val=\"").concat(rtl === "rtl" ? "1" : "0", "\"/></w:rPr><w:t xml:space=\"preserve\">").concat(text.replace(/&/g, "&amp;").replace(/</g, "&lt;"), "</w:t></w:r></w:p>"));
    };
    p(cv.fullName || "CV", true, 36);
    if (cv.headline) p(cv.headline, true, 24);
    p([cv.city, cv.country, cv.phone, cv.email].filter(Boolean).join("  |  "));
    if (cv.summary) {
      p(cv.lang === "ar" ? "\u0627\u0644\u0645\u0644\u062E\u0635 \u0627\u0644\u0645\u0647\u0646\u064A" : "Professional Summary", true, 24);
      p(cv.summary);
    }
    if ((_a = cv.shortBio) == null ? void 0 : _a.trim()) {
      p(cv.lang === "ar" ? "\u0646\u0628\u0630\u0629 \u0642\u0635\u064A\u0631\u0629" : "Short bio", true, 24);
      p(cv.shortBio.trim());
    }
    var realExp = cv.experiences.filter(function (e) {
      return e.title || e.company;
    });
    if (realExp.length) {
      p(cv.lang === "ar" ? "\u0627\u0644\u062E\u0628\u0631\u0627\u062A \u0627\u0644\u0639\u0645\u0644\u064A\u0629" : "Work Experience", true, 24);
      realExp.forEach(function (e) {
        p("".concat(e.title, " \u2014 ").concat(e.company, "  ").concat(_rangeLabel(e.start, e.end, e.current, cv.lang)), true);
        _bulletsOf(e.bullets).forEach(function (b) {
          return p("\u2022 ".concat(b));
        });
      });
    }
    var edu = cv.education.filter(function (e) {
      return e.school || e.field;
    });
    if (edu.length) {
      p(cv.lang === "ar" ? "\u0627\u0644\u062A\u0639\u0644\u064A\u0645" : "Education", true, 24);
      edu.forEach(function (e) {
        p("".concat(_DEGREE_LABELS[e.degreeLevel][cv.lang], " ").concat(e.field, " \u2014 ").concat(e.school).concat(e.gpa ? " \xB7 GPA ".concat(e.gpa, "/").concat(e.gpaScale) : "").concat(e.year ? " \xB7 ".concat(e.year) : ""));
      });
    }
    if (cv.skills.trim()) {
      p(cv.lang === "ar" ? "\u0627\u0644\u0645\u0647\u0627\u0631\u0627\u062A" : "Skills", true, 24);
      p(cv.skills);
    }
    var courses = cv.courses.filter(function (c) {
      return c.name;
    });
    if (courses.length) {
      p(cv.lang === "ar" ? "\u0627\u0644\u062F\u0648\u0631\u0627\u062A \u0627\u0644\u062A\u062F\u0631\u064A\u0628\u064A\u0629" : "Training", true, 24);
      courses.forEach(function (c) {
        var acc = c.accredited ? _ACCREDIT_LABELS[c.accredited][cv.lang] : "";
        p("".concat(c.name, " \u2014 ").concat(c.issuer, " ").concat([c.year, acc].filter(Boolean).join(" \xB7 ")), true);
        if (c.gained) p(c.gained);
      });
    }
    return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n<w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\">\n  <w:body>\n    ".concat(paras.join(""), "\n    <w:sectPr><w:pgSz w:w=\"11906\" w:h=\"16838\"/><w:pgMar w:top=\"1134\" w:right=\"1134\" w:bottom=\"1134\" w:left=\"1134\"/></w:sectPr>\n  </w:body>\n</w:document>");
  }

  // ../naje-qv/src/lib/motionStudio.ts
  var motionStudio_exports = {};
  __export(motionStudio_exports, {
    ALPHA_HONESTY: function ALPHA_HONESTY() {
      return _ALPHA_HONESTY;
    },
    AUDIENCES: function AUDIENCES() {
      return _AUDIENCES;
    },
    BACKDROPS: function BACKDROPS() {
      return _BACKDROPS;
    },
    BRAND_VOICES: function BRAND_VOICES() {
      return _BRAND_VOICES;
    },
    CAMERAS: function CAMERAS() {
      return _CAMERAS;
    },
    COLOR_PALETTES: function COLOR_PALETTES() {
      return _COLOR_PALETTES;
    },
    DIRECTOR_STEPS: function DIRECTOR_STEPS() {
      return _DIRECTOR_STEPS;
    },
    HERO_PRESETS: function HERO_PRESETS() {
      return _HERO_PRESETS;
    },
    INDUSTRIES: function INDUSTRIES() {
      return _INDUSTRIES;
    },
    INDUSTRY_STYLE: function INDUSTRY_STYLE() {
      return _INDUSTRY_STYLE;
    },
    INTENSITIES: function INTENSITIES() {
      return _INTENSITIES;
    },
    KIND_OPTIONS: function KIND_OPTIONS() {
      return _KIND_OPTIONS;
    },
    LANGUAGES: function LANGUAGES() {
      return _LANGUAGES;
    },
    LIGHTS: function LIGHTS() {
      return _LIGHTS;
    },
    LOGO_BEHAVIORS: function LOGO_BEHAVIORS() {
      return _LOGO_BEHAVIORS;
    },
    LOGO_FINISHES: function LOGO_FINISHES() {
      return _LOGO_FINISHES;
    },
    LOGO_POSITIONS: function LOGO_POSITIONS() {
      return _LOGO_POSITIONS;
    },
    MOTIONS: function MOTIONS() {
      return _MOTIONS;
    },
    MOTION_STORAGE_KEY: function MOTION_STORAGE_KEY() {
      return _MOTION_STORAGE_KEY;
    },
    NAME_SCRIPTS: function NAME_SCRIPTS() {
      return _NAME_SCRIPTS;
    },
    OUTRO_CTAS: function OUTRO_CTAS() {
      return _OUTRO_CTAS;
    },
    OUTRO_LAYOUTS: function OUTRO_LAYOUTS() {
      return _OUTRO_LAYOUTS;
    },
    PLATFORMS: function PLATFORMS() {
      return _PLATFORMS;
    },
    PROJECT_TYPES: function PROJECT_TYPES() {
      return _PROJECT_TYPES;
    },
    PROMPT_HANDOFF_KEY: function PROMPT_HANDOFF_KEY() {
      return _PROMPT_HANDOFF_KEY;
    },
    SOUND_HONESTY: function SOUND_HONESTY() {
      return _SOUND_HONESTY;
    },
    SOUND_OPTIONS: function SOUND_OPTIONS() {
      return _SOUND_OPTIONS;
    },
    STYLE_CATEGORIES: function STYLE_CATEGORIES() {
      return _STYLE_CATEGORIES;
    },
    STYLE_TEMPLATES: function STYLE_TEMPLATES() {
      return _STYLE_TEMPLATES;
    },
    TEXT_ANIMS: function TEXT_ANIMS() {
      return _TEXT_ANIMS;
    },
    VARIATIONS: function VARIATIONS() {
      return _VARIATIONS;
    },
    apiAspect: function apiAspect() {
      return _apiAspect;
    },
    applyHandoff: function applyHandoff() {
      return _applyHandoff;
    },
    applyHeroPreset: function applyHeroPreset() {
      return _applyHeroPreset;
    },
    applyTemplate: function applyTemplate() {
      return _applyTemplate;
    },
    applyVariation: function applyVariation() {
      return _applyVariation;
    },
    autoBrandPatch: function autoBrandPatch() {
      return _autoBrandPatch;
    },
    composeMotionPrompt: function composeMotionPrompt() {
      return _composeMotionPrompt;
    },
    computeMotionPlan: function computeMotionPlan() {
      return _computeMotionPlan;
    },
    contrastWarn: function contrastWarn() {
      return _contrastWarn;
    },
    designExplanation: function designExplanation() {
      return _designExplanation;
    },
    directorStepForProgress: function directorStepForProgress() {
      return _directorStepForProgress;
    },
    draftPracticeHints: function draftPracticeHints() {
      return _draftPracticeHints;
    },
    emptyDraft: function emptyDraft() {
      return _emptyDraft;
    },
    generatePaletteFromPrimary: function generatePaletteFromPrimary() {
      return _generatePaletteFromPrimary;
    },
    isHex: function isHex() {
      return _isHex;
    },
    loadDraft: function loadDraft() {
      return _loadDraft;
    },
    motionFilename: function motionFilename() {
      return _motionFilename;
    },
    najeUnderstood: function najeUnderstood() {
      return _najeUnderstood;
    },
    rasterizeLogo: function rasterizeLogo() {
      return _rasterizeLogo;
    },
    readPromptHandoff: function readPromptHandoff() {
      return _readPromptHandoff;
    },
    resolveSlot: function resolveSlot() {
      return _resolveSlot;
    },
    sampleLogoPalette: function sampleLogoPalette() {
      return _sampleLogoPalette;
    },
    saveDraft: function saveDraft() {
      return _saveDraft;
    },
    slotLabelAr: function slotLabelAr() {
      return _slotLabelAr;
    },
    stripDataUrl: function stripDataUrl() {
      return _stripDataUrl;
    },
    surpriseDirection: function surpriseDirection() {
      return _surpriseDirection;
    }
  });
  var _MOTION_STORAGE_KEY = "naje-motion-draft-v1";
  var _PROMPT_HANDOFF_KEY = "naje-prompt-handoff";
  var _KIND_OPTIONS = [{
    id: "intro",
    ar: "\u0627\u0646\u062A\u0631\u0648",
    en: "Create Intro",
    hint: "\u0645\u0642\u062F\u0645\u0629 \u0642\u0628\u0644 \u0623\u0646 \u064A\u0628\u062F\u0623 \u0627\u0644\u0645\u062D\u062A\u0648\u0649"
  }, {
    id: "outro",
    ar: "\u0623\u0648\u062A\u0631\u0648",
    en: "Create Outro",
    hint: "\u062E\u0627\u062A\u0645\u0629 \u0628\u0639\u062F \u0627\u0644\u0645\u062D\u062A\u0648\u0649 \u0648\u062F\u0639\u0648\u0629 \u0648\u0627\u0636\u062D\u0629"
  }, {
    id: "both",
    ar: "\u0627\u0644\u0627\u062B\u0646\u0627\u0646",
    en: "Create Both",
    hint: "\u0627\u0646\u062A\u0631\u0648 \u062B\u0645 \u0623\u0648\u062A\u0631\u0648 \u0643\u0639\u0645\u0644\u064A\u062A\u064A\u0646 \u0645\u062A\u062A\u0627\u0628\u0639\u062A\u064A\u0646"
  }, {
    id: "logo",
    ar: "\u062A\u062D\u0631\u064A\u0643 \u0627\u0644\u0634\u0639\u0627\u0631",
    en: "Logo Animation",
    hint: "\u0648\u062E\u0632\u0629 \u062A\u064F\u062D\u064A\u064A \u0627\u0644\u0639\u0644\u0627\u0645\u0629 \u0648\u062A\u062B\u0628\u062A\u0647\u0627"
  }];
  var _HERO_PRESETS = [{
    id: "podcast",
    ar: "\u0628\u0648\u062F\u0643\u0627\u0633\u062A",
    en: "Podcast Opener",
    hint: "\u0625\u0639\u062F\u0627\u062F \u062C\u0627\u0647\u0632: \u0627\u0646\u062A\u0631\u0648 \u062F\u0627\u0641\u0626 \u0628\u0623\u0633\u0644\u0648\u0628 \u0628\u0648\u062F\u0643\u0627\u0633\u062A \u2014 \u0644\u064A\u0633\u062A \u0646\u0648\u0639\u0627\u064B \u062C\u062F\u064A\u062F\u0627\u064B \u0644\u0644\u0645\u062D\u0631\u0651\u0643",
    kind: "intro",
    styleId: "podcast",
    patch: {
      kind: "intro",
      industry: "podcast",
      styleId: "podcast",
      projectType: "podcast",
      platform: "podcast",
      audience: "creator",
      brandVoice: "friendly"
    }
  }, {
    id: "channel",
    ar: "\u062D\u0632\u0645\u0629 \u0642\u0646\u0627\u0629",
    en: "Channel Package",
    hint: "\u0625\u0639\u062F\u0627\u062F \u062C\u0627\u0647\u0632: \u0627\u0646\u062A\u0631\u0648 \u0648\u0623\u0648\u062A\u0631\u0648 \u0633\u064A\u0646\u0645\u0627\u0626\u064A \u2014 \u0639\u0645\u0644\u064A\u062A\u0627\u0646 \u0645\u062A\u062A\u0627\u0628\u0639\u062A\u0627\u0646 \u0644\u0627 \u0645\u0644\u0641 \u0648\u0627\u062D\u062F",
    kind: "both",
    styleId: "cinematic",
    patch: {
      kind: "both",
      industry: "channel",
      styleId: "cinematic",
      projectType: "channel",
      platform: "youtube",
      audience: "channel",
      brandVoice: "cinematic"
    }
  }];
  var _PLATFORMS = [{
    id: "youtube",
    ar: "\u064A\u0648\u062A\u064A\u0648\u0628"
  }, {
    id: "tiktok",
    ar: "\u062A\u064A\u0643 \u062A\u0648\u0643"
  }, {
    id: "instagram",
    ar: "\u0625\u0646\u0633\u062A\u063A\u0631\u0627\u0645"
  }, {
    id: "podcast",
    ar: "\u0628\u0648\u062F\u0643\u0627\u0633\u062A"
  }, {
    id: "corporate",
    ar: "\u0634\u0631\u0643\u0627\u062A"
  }];
  var _PROJECT_TYPES = [{
    id: "youtube_intro",
    ar: "\u0627\u0646\u062A\u0631\u0648 \u064A\u0648\u062A\u064A\u0648\u0628",
    en: "YouTube intro bumper"
  }, {
    id: "youtube_outro",
    ar: "\u0623\u0648\u062A\u0631\u0648 \u064A\u0648\u062A\u064A\u0648\u0628",
    en: "YouTube outro / end card"
  }, {
    id: "tiktok",
    ar: "\u062A\u064A\u0643 \u062A\u0648\u0643",
    en: "TikTok ident"
  }, {
    id: "instagram",
    ar: "\u0625\u0646\u0633\u062A\u063A\u0631\u0627\u0645",
    en: "Instagram ident"
  }, {
    id: "reels",
    ar: "\u0631\u064A\u0644\u0632",
    en: "Reels opener"
  }, {
    id: "shorts",
    ar: "\u0634\u0648\u0631\u062A\u0633",
    en: "Shorts ident"
  }, {
    id: "podcast",
    ar: "\u0628\u0648\u062F\u0643\u0627\u0633\u062A",
    en: "podcast opener"
  }, {
    id: "corporate",
    ar: "\u0634\u0631\u0643\u0627\u062A",
    en: "corporate ident"
  }, {
    id: "company_presentation",
    ar: "\u0639\u0631\u0636 \u0634\u0631\u0643\u0629",
    en: "company presentation opener"
  }, {
    id: "advertisement",
    ar: "\u0625\u0639\u0644\u0627\u0646",
    en: "advertisement bumper \u2014 still an ident, not a product commercial"
  }, {
    id: "product_video",
    ar: "\u0641\u064A\u062F\u064A\u0648 \u0645\u0646\u062A\u062C",
    en: "product-video opener ident"
  }, {
    id: "educational",
    ar: "\u062A\u0639\u0644\u064A\u0645\u064A",
    en: "educational opener"
  }, {
    id: "news",
    ar: "\u0623\u062E\u0628\u0627\u0631",
    en: "news bumper \u2014 original, never imitate a real network"
  }, {
    id: "gaming",
    ar: "\u0623\u0644\u0639\u0627\u0628",
    en: "gaming ident"
  }, {
    id: "sports",
    ar: "\u0631\u064A\u0627\u0636\u0629",
    en: "sports ident"
  }, {
    id: "fashion",
    ar: "\u0623\u0632\u064A\u0627\u0621",
    en: "fashion ident"
  }, {
    id: "restaurant",
    ar: "\u0645\u0637\u0639\u0645",
    en: "restaurant / hospitality ident"
  }, {
    id: "realestate",
    ar: "\u0639\u0642\u0627\u0631\u0627\u062A",
    en: "real-estate ident"
  }, {
    id: "technology",
    ar: "\u062A\u0642\u0646\u064A\u0629",
    en: "technology ident"
  }, {
    id: "personal_brand",
    ar: "\u0639\u0644\u0627\u0645\u0629 \u0634\u062E\u0635\u064A\u0629",
    en: "personal-brand ident"
  }, {
    id: "event",
    ar: "\u0641\u0639\u0627\u0644\u064A\u0629",
    en: "event opener"
  }, {
    id: "wedding",
    ar: "\u0645\u0646\u0627\u0633\u0628\u0629 / \u0632\u0641\u0627\u0641",
    en: "wedding / ceremony ident \u2014 tasteful, not a template clone"
  }, {
    id: "documentary",
    ar: "\u0648\u062B\u0627\u0626\u0642\u064A",
    en: "documentary opener"
  }, {
    id: "film",
    ar: "\u0641\u064A\u0644\u0645",
    en: "film-title ident"
  }, {
    id: "channel",
    ar: "\u062D\u0632\u0645\u0629 \u0642\u0646\u0627\u0629",
    en: "channel package ident"
  }, {
    id: "logo_sting",
    ar: "\u0648\u062E\u0632\u0629 \u0634\u0639\u0627\u0631",
    en: "logo sting only"
  }, {
    id: "other",
    ar: "\u0623\u062E\u0631\u0649",
    en: "custom ident"
  }];
  var _SOUND_OPTIONS = [{
    id: "none",
    ar: "\u0635\u0627\u0645\u062A",
    en: "silent ident \u2014 no designed sting, no music bed, no vocals"
  }, {
    id: "cinematic",
    ar: "\u0633\u064A\u0646\u0645\u0627\u0626\u064A",
    en: "cinematic low swell and a tasteful impact, no melody that sings, no vocals"
  }, {
    id: "corporate",
    ar: "\u0634\u0631\u0643\u0627\u062A",
    en: "polished corporate ident sting, no speech"
  }, {
    id: "digital",
    ar: "\u0631\u0642\u0645\u064A",
    en: "clean digital tick and a short precision hit, no speech"
  }, {
    id: "impact",
    ar: "\u0636\u0631\u0628\u0629",
    en: "short athletic ident hit, no crowd, no commentary"
  }, {
    id: "whoosh",
    ar: "\u0648\u0634",
    en: "brief tasteful whoosh into a clean lockup, no vocals"
  }, {
    id: "minimal",
    ar: "\u062E\u0641\u064A\u0641",
    en: "almost silent: a single soft tick, then stillness"
  }, {
    id: "epic",
    ar: "\u0645\u0644\u062D\u0645\u064A",
    en: "epic ident swell that resolves quickly, no choir lyrics, no vocals"
  }, {
    id: "luxury",
    ar: "\u0641\u0627\u062E\u0631",
    en: "restrained luxury whoosh and a soft golden impact, no melody that sings, no vocals"
  }, {
    id: "technology",
    ar: "\u062A\u0642\u0646\u064A",
    en: "precise tech ident ticks resolving into a clean hit, no speech"
  }, {
    id: "ambient",
    ar: "\u0623\u062C\u0648\u0627\u0621",
    en: "quiet ambient air under the ident, no melody, no vocals"
  }];
  var _SOUND_HONESTY = "\u0627\u0644\u0635\u0648\u062A \u064A\u064F\u062E\u0628\u0632 \u0641\u064A \u062A\u0648\u062C\u064A\u0647 \u0627\u0644\u0645\u062E\u0631\u062C \u2014 \u0644\u064A\u0633 \u0645\u0643\u062A\u0628\u0629 \u0645\u0648\u0633\u064A\u0642\u0649 \u0645\u0646\u0641\u0635\u0644\u0629 \u0648\u0644\u0627 \u0645\u0644\u0641 \u0635\u0648\u062A \u0645\u0633\u062A\u0642\u0644";
  var _ALPHA_HONESTY = "\u0627\u0644\u0645\u062D\u0631\u0643 \u064A\u0635\u062F\u0651\u0631 MP4 \u062F\u0648\u0646 \u0642\u0646\u0627\u0629 \u0623\u0644\u0641\u0627. \u0644\u0627 \u062E\u0644\u0641\u064A\u0629 \u0634\u0641\u0627\u0641\u0629 \u062D\u0642\u064A\u0642\u064A\u0629.";
  var _STYLE_CATEGORIES = [{
    id: "all",
    ar: "\u0627\u0644\u0643\u0644"
  }, {
    id: "luxe",
    ar: "\u0641\u0627\u062E\u0631"
  }, {
    id: "broadcast",
    ar: "\u0628\u062B"
  }, {
    id: "energy",
    ar: "\u0637\u0627\u0642\u0629"
  }, {
    id: "learn",
    ar: "\u062A\u0639\u0644\u064A\u0645"
  }];
  var _INDUSTRIES = [{
    id: "tech",
    ar: "\u062A\u0642\u0646\u064A\u0629"
  }, {
    id: "media",
    ar: "\u0625\u0639\u0644\u0627\u0645"
  }, {
    id: "education",
    ar: "\u062A\u0639\u0644\u064A\u0645"
  }, {
    id: "podcast",
    ar: "\u0628\u0648\u062F\u0643\u0627\u0633\u062A"
  }, {
    id: "games",
    ar: "\u0623\u0644\u0639\u0627\u0628"
  }, {
    id: "fashion",
    ar: "\u0623\u0632\u064A\u0627\u0621"
  }, {
    id: "food",
    ar: "\u0637\u0639\u0627\u0645"
  }, {
    id: "realestate",
    ar: "\u0639\u0642\u0627\u0631\u0627\u062A"
  }, {
    id: "corporate",
    ar: "\u0634\u0631\u0643\u0627\u062A"
  }, {
    id: "personal",
    ar: "\u0634\u062E\u0635\u064A"
  }, {
    id: "channel",
    ar: "\u0642\u0646\u0627\u0629"
  }, {
    id: "finance",
    ar: "\u0645\u0627\u0644\u064A\u0629"
  }, {
    id: "healthcare",
    ar: "\u0635\u062D\u0629"
  }, {
    id: "consulting",
    ar: "\u0627\u0633\u062A\u0634\u0627\u0631\u0627\u062A"
  }, {
    id: "retail",
    ar: "\u062A\u062C\u0632\u0626\u0629"
  }, {
    id: "nonprofit",
    ar: "\u063A\u064A\u0631 \u0631\u0628\u062D\u064A"
  }, {
    id: "university",
    ar: "\u062C\u0627\u0645\u0639\u0629"
  }, {
    id: "school",
    ar: "\u0645\u062F\u0631\u0633\u0629"
  }, {
    id: "government",
    ar: "\u062D\u0643\u0648\u0645\u064A"
  }, {
    id: "sports",
    ar: "\u0631\u064A\u0627\u0636\u0629"
  }, {
    id: "restaurant",
    ar: "\u0645\u0637\u0639\u0645"
  }, {
    id: "event",
    ar: "\u0641\u0639\u0627\u0644\u064A\u0629"
  }, {
    id: "wedding",
    ar: "\u0645\u0646\u0627\u0633\u0628\u0629"
  }];
  var _AUDIENCES = [{
    id: "personal",
    ar: "\u0639\u0644\u0627\u0645\u0629 \u0634\u062E\u0635\u064A\u0629"
  }, {
    id: "creator",
    ar: "\u0635\u0627\u0646\u0639 \u0645\u062D\u062A\u0648\u0649"
  }, {
    id: "company",
    ar: "\u0634\u0631\u0643\u0629"
  }, {
    id: "org",
    ar: "\u062C\u0647\u0629"
  }, {
    id: "channel",
    ar: "\u0642\u0646\u0627\u0629"
  }, {
    id: "product",
    ar: "\u0645\u0646\u062A\u062C"
  }, {
    id: "service",
    ar: "\u062E\u062F\u0645\u0629"
  }, {
    id: "event",
    ar: "\u0641\u0639\u0627\u0644\u064A\u0629"
  }, {
    id: "community",
    ar: "\u0645\u062C\u062A\u0645\u0639"
  }, {
    id: "other",
    ar: "\u0623\u062E\u0631\u0649"
  }];
  var _LANGUAGES = [{
    id: "ar",
    ar: "\u0639\u0631\u0628\u064A"
  }, {
    id: "en",
    ar: "English"
  }, {
    id: "bilingual",
    ar: "\u062B\u0646\u0627\u0626\u064A"
  }];
  var _NAME_SCRIPTS = [{
    id: "as_typed",
    ar: "\u0643\u0645\u0627 \u0643\u064F\u062A\u0628",
    en: "spell the brand name exactly as typed, in its original script"
  }, {
    id: "ar",
    ar: "\u0646\u0627\u062C\u064A",
    en: "render the brand name in Arabic script only if it can be spelled perfectly connected RTL; otherwise hold the logo only"
  }, {
    id: "en",
    ar: "NAJE",
    en: "render the brand name in Latin capitals / English letterforms, spelled exactly"
  }, {
    id: "bilingual",
    ar: "\u0646\u0627\u062C\u064A | NAJE",
    en: "bilingual lockup of the brand name (Arabic RTL + Latin), do not collide scripts; omit a line rather than misspell it"
  }];
  var _BRAND_VOICES = [{
    id: "professional",
    ar: "\u0645\u0647\u0646\u064A",
    en: "professional, composed, trustworthy"
  }, {
    id: "bold",
    ar: "\u062C\u0631\u064A\u0621",
    en: "bold, confident, still premium"
  }, {
    id: "elegant",
    ar: "\u0623\u0646\u064A\u0642",
    en: "elegant, restrained, high-finish"
  }, {
    id: "friendly",
    ar: "\u0648\u062F\u0648\u062F",
    en: "warm, approachable, never childish chaos"
  }, {
    id: "technical",
    ar: "\u062A\u0642\u0646\u064A",
    en: "precise, engineered, cool"
  }, {
    id: "youthful",
    ar: "\u0634\u0628\u0627\u0628\u064A",
    en: "youthful energy with readable lockup"
  }, {
    id: "corporate",
    ar: "\u0634\u0631\u0643\u0627\u062A",
    en: "corporate broadcast confidence"
  }, {
    id: "cinematic",
    ar: "\u0633\u064A\u0646\u0645\u0627\u0626\u064A",
    en: "cinematic atmosphere, filmic pacing"
  }, {
    id: "minimal",
    ar: "\u0628\u0633\u064A\u0637",
    en: "minimal, quiet, generous negative space"
  }];
  var _MOTIONS = [{
    id: "reveal",
    ar: "\u0643\u0634\u0641",
    en: "elegant progressive reveal of the mark from atmosphere"
  }, {
    id: "assemble",
    ar: "\u062A\u062C\u0645\u064A\u0639",
    en: "brand elements assemble into a precise lockup"
  }, {
    id: "morph",
    ar: "\u062A\u062D\u0648\u0651\u0644",
    en: "abstract brand-colored forms resolve INTO the undistorted logo \u2014 never morph the logo itself into another mark"
  }, {
    id: "light_sweep",
    ar: "\u0645\u0633\u062D \u0636\u0648\u0626\u064A",
    en: "a controlled light sweep across the logo surface"
  }, {
    id: "particle",
    ar: "\u062C\u0632\u064A\u0626\u0627\u062A",
    en: "fine particles coalesce into the undistorted logo"
  }, {
    id: "rotation_3d",
    ar: "\u062F\u0648\u0631\u0627\u0646 \u062B\u0644\u0627\u062B\u064A",
    en: "a brief 3D rotation that settles into a flat undistorted lockup \u2014 no extrusion that breaks letterforms"
  }, {
    id: "camera_push",
    ar: "\u0627\u0642\u062A\u0631\u0627\u0628 \u0643\u0627\u0645\u064A\u0631\u0627",
    en: "motivated camera push into the brand lockup"
  }, {
    id: "cinematic_reveal",
    ar: "\u0643\u0634\u0641 \u0633\u064A\u0646\u0645\u0627\u0626\u064A",
    en: "cinematic atmospheric reveal, haze then lockup"
  }, {
    id: "glitch",
    ar: "\u063A\u0644\u064A\u062A\u0634",
    en: "brief tasteful digital glitch that resolves instantly into a clean mark \u2014 never chaotic"
  }, {
    id: "liquid",
    ar: "\u0633\u0627\u0626\u0644",
    en: "liquid metallic / ink motion that resolves into the undistorted logo"
  }, {
    id: "smoke",
    ar: "\u062F\u062E\u0627\u0646",
    en: "cinematic smoke / atmosphere that parts to reveal the undistorted mark"
  }, {
    id: "energy",
    ar: "\u0637\u0627\u0642\u0629",
    en: "controlled energy ribbons of brand light that form the lockup, then go still"
  }, {
    id: "minimal_fade",
    ar: "\u0638\u0647\u0648\u0631 \u0628\u0633\u064A\u0637",
    en: "minimal fade-up, almost still, premium restraint"
  }];
  var _INTENSITIES = [{
    id: "subtle",
    ar: "\u062E\u0641\u064A\u0641",
    en: "subtle, restrained, luxury pacing"
  }, {
    id: "balanced",
    ar: "\u0645\u062A\u0648\u0627\u0632\u0646",
    en: "balanced broadcast pacing"
  }, {
    id: "dynamic",
    ar: "\u062F\u064A\u0646\u0627\u0645\u064A\u0643\u064A",
    en: "dynamic but still premium \u2014 no chaotic cuts"
  }, {
    id: "extreme",
    ar: "\u0623\u0642\u0635\u0649",
    en: "high-energy extreme motion that MUST still resolve to a readable undistorted logo hold \u2014 never unreadable"
  }];
  var _CAMERAS = [{
    id: "static",
    ar: "\u062B\u0627\u0628\u062A\u0629",
    en: "locked-off static camera"
  }, {
    id: "slow_push",
    ar: "\u0627\u0642\u062A\u0631\u0627\u0628 \u0628\u0637\u064A\u0621",
    en: "slow cinematic push-in"
  }, {
    id: "zoom_in",
    ar: "\u062A\u0643\u0628\u064A\u0631",
    en: "controlled zoom-in onto the mark"
  }, {
    id: "zoom_out",
    ar: "\u062A\u0635\u063A\u064A\u0631",
    en: "controlled zoom-out that reveals the full lockup"
  }, {
    id: "orbit",
    ar: "\u0645\u062F\u0627\u0631",
    en: "gentle orbital move around the lockup"
  }, {
    id: "pan",
    ar: "\u0628\u0627\u0646",
    en: "slow motivated pan that settles on the centered mark"
  }, {
    id: "tracking",
    ar: "\u062A\u062A\u0628\u0651\u0639",
    en: "gentle tracking move, lockup remains readable"
  }, {
    id: "dolly",
    ar: "\u062F\u0648\u0644\u0644\u064A \u0633\u064A\u0646\u0645\u0627\u0626\u064A",
    en: "cinematic dolly in, no handheld shake"
  }];
  var _LIGHTS = [{
    id: "soft",
    ar: "\u0646\u0627\u0639\u0645\u0629",
    en: "soft even studio wrap"
  }, {
    id: "studio",
    ar: "\u0627\u0633\u062A\u0648\u062F\u064A\u0648",
    en: "clean three-point studio lighting"
  }, {
    id: "cinematic",
    ar: "\u0633\u064A\u0646\u0645\u0627\u0626\u064A\u0629",
    en: "cinematic contrast, shaped shadows, volumetric haze"
  }, {
    id: "high_contrast",
    ar: "\u062A\u0628\u0627\u064A\u0646 \u0639\u0627\u0644\u064D",
    en: "high contrast, graphic, still readable"
  }, {
    id: "neon",
    ar: "\u0646\u064A\u0648\u0646",
    en: "controlled neon accents, never nightclub chaos"
  }, {
    id: "volumetric",
    ar: "\u062D\u062C\u0645\u064A\u0629",
    en: "volumetric god-rays and haze, logo remains sharp"
  }, {
    id: "golden",
    ar: "\u0630\u0647\u0628\u064A\u0629",
    en: "golden warm key with tasteful speculars"
  }, {
    id: "cold",
    ar: "\u0628\u0627\u0631\u062F\u0629",
    en: "cold steel-blue key, premium not clinical"
  }, {
    id: "dramatic",
    ar: "\u062F\u0631\u0627\u0645\u064A\u0629",
    en: "dramatic chiaroscuro, single hero key"
  }, {
    id: "minimal",
    ar: "\u062E\u0641\u064A\u0641\u0629",
    en: "minimal lighting, almost flat, luxury restraint"
  }];
  var _BACKDROPS = [{
    id: "solid",
    ar: "\u0644\u0648\u0646 \u0645\u0633\u0637\u062D",
    en: "solid brand-color field"
  }, {
    id: "gradient",
    ar: "\u062A\u062F\u0631\u0651\u062C",
    en: "subtle brand gradient"
  }, {
    id: "abstract",
    ar: "\u062A\u062C\u0631\u064A\u062F\u064A",
    en: "abstract brand-colored geometry, never a screensaver"
  }, {
    id: "particles",
    ar: "\u062C\u0632\u064A\u0626\u0627\u062A",
    en: "sparse atmospheric particles, never a screensaver"
  }, {
    id: "studio",
    ar: "\u0627\u0633\u062A\u0648\u062F\u064A\u0648",
    en: "dark professional studio cyclorama"
  }, {
    id: "cinematic",
    ar: "\u0633\u064A\u0646\u0645\u0627\u0626\u064A",
    en: "cinematic dark stage with tasteful atmosphere"
  }, {
    id: "dark",
    ar: "\u062F\u0627\u0643\u0646",
    en: "deep dark void with a hint of brand light"
  }, {
    id: "space",
    ar: "\u0641\u0636\u0627\u0621",
    en: "deep space atmosphere with brand-colored nebula hints, logo sharp in foreground"
  }, {
    id: "tech",
    ar: "\u062A\u0642\u0646\u064A",
    en: "subtle tech grid / data field, never a HUD overlay of fake UI"
  }, {
    id: "nature",
    ar: "\u0637\u0628\u064A\u0639\u0629",
    en: "restrained natural atmosphere (mist, dusk) behind the lockup"
  }];
  var _LOGO_BEHAVIORS = [{
    id: "center_hold",
    ar: "\u062B\u0628\u0627\u062A \u0641\u064A \u0627\u0644\u0648\u0633\u0637",
    en: "logo holds center frame, undistorted"
  }, {
    id: "scale_in",
    ar: "\u062A\u0643\u0628\u064A\u0631 \u062F\u062E\u0648\u0644",
    en: "logo scales in to a centered lockup, no squash or stretch"
  }, {
    id: "light_sweep",
    ar: "\u0645\u0633\u062D \u0636\u0648\u0626\u064A",
    en: "logo is already formed; a light sweep reveals material and finish"
  }, {
    id: "depth",
    ar: "\u0639\u0645\u0642 \u062E\u0641\u064A\u0641",
    en: "subtle depth / parallax around the mark, logo itself stays undistorted and flat-true"
  }];
  var _LOGO_POSITIONS = [{
    id: "center",
    ar: "\u0648\u0633\u0637",
    en: "logo locked to frame center"
  }, {
    id: "left",
    ar: "\u064A\u0633\u0627\u0631",
    en: "logo locked left, still inside title-safe"
  }, {
    id: "right",
    ar: "\u064A\u0645\u064A\u0646",
    en: "logo locked right, still inside title-safe"
  }, {
    id: "top",
    ar: "\u0623\u0639\u0644\u0649",
    en: "logo in the upper third, inside title-safe"
  }, {
    id: "bottom",
    ar: "\u0623\u0633\u0641\u0644",
    en: "logo in the lower third, inside title-safe, clear of platform UI"
  }];
  var _LOGO_FINISHES = [{
    id: "none",
    ar: "\u0628\u062F\u0648\u0646",
    en: "no extra material treatment on the mark"
  }, {
    id: "glow",
    ar: "\u062A\u0648\u0647\u062C",
    en: "subtle brand-color glow around the mark, never blooming over letterforms"
  }, {
    id: "shadow",
    ar: "\u0638\u0644",
    en: "soft contact shadow under the mark"
  }, {
    id: "reflection",
    ar: "\u0627\u0646\u0639\u0643\u0627\u0633",
    en: "tasteful floor reflection that does not split or duplicate the mark"
  }];
  var _TEXT_ANIMS = [{
    id: "fade",
    ar: "\u0638\u0647\u0648\u0631",
    en: "clean fade-up of type"
  }, {
    id: "slide",
    ar: "\u0627\u0646\u0632\u0644\u0627\u0642",
    en: "short elegant slide into place"
  }, {
    id: "type",
    ar: "\u0643\u062A\u0627\u0628\u0629",
    en: "brief type-on that finishes spelled correctly \u2014 never mid-glyph garbage"
  }, {
    id: "reveal",
    ar: "\u0643\u0634\u0641",
    en: "mask reveal of the line, letters stay intact"
  }, {
    id: "tracking",
    ar: "\u062A\u062A\u0628\u0651\u0639 \u0627\u0644\u062D\u0631\u0648\u0641",
    en: "subtle tracking settle, letters never scramble"
  }, {
    id: "split",
    ar: "\u0627\u0646\u0642\u0633\u0627\u0645",
    en: "split-line settle into a single readable lockup"
  }, {
    id: "scale",
    ar: "\u062A\u0643\u0628\u064A\u0631",
    en: "gentle scale-in of type, no bounce cartoon"
  }, {
    id: "blur",
    ar: "\u0636\u0628\u0627\u0628",
    en: "short blur-to-sharp of type"
  }, {
    id: "mask",
    ar: "\u0642\u0646\u0627\u0639",
    en: "geometric mask wipe revealing the line"
  }, {
    id: "kinetic",
    ar: "\u062D\u0631\u0643\u064A",
    en: "restrained kinetic type that ends perfectly spelled and still"
  }, {
    id: "minimal",
    ar: "\u0628\u0633\u064A\u0637",
    en: "almost no type motion \u2014 it is simply there"
  }];
  var _OUTRO_CTAS = [{
    id: "subscribe",
    ar: "\u0627\u0634\u062A\u0631\u0643",
    en: "Subscribe / \u0627\u0634\u062A\u0631\u0643 end-card, spelled correctly, platform-safe"
  }, {
    id: "follow",
    ar: "\u062A\u0627\u0628\u0639",
    en: "Follow / \u062A\u0627\u0628\u0639\u0646\u0627, clean social end-card"
  }, {
    id: "website",
    ar: "\u0632\u0631 \u0627\u0644\u0645\u0648\u0642\u0639",
    en: "Visit website lockup with the supplied URL only"
  }, {
    id: "contact",
    ar: "\u062A\u0648\u0627\u0635\u0644 \u0645\u0639\u0646\u0627",
    en: "Contact us end-card, no invented phone number"
  }, {
    id: "shop",
    ar: "\u062A\u0633\u0648\u0651\u0642 \u0627\u0644\u0622\u0646",
    en: "Shop now end-card, no fake catalogue"
  }, {
    id: "watch_next",
    ar: "\u0634\u0627\u0647\u062F \u0627\u0644\u062A\u0627\u0644\u064A",
    en: "Watch next / end-card prompt, no fake recommended-video thumbnails"
  }, {
    id: "see_you",
    ar: "\u0625\u0644\u0649 \u0627\u0644\u0644\u0642\u0627\u0621",
    en: "See you next time / \u0625\u0644\u0649 \u0627\u0644\u0644\u0642\u0627\u0621, warm close"
  }, {
    id: "logo_hold",
    ar: "\u062B\u0628\u0627\u062A \u0627\u0644\u0634\u0639\u0627\u0631",
    en: "no extra CTA copy \u2014 end on a clean logo hold only"
  }, {
    id: "custom",
    ar: "\u0645\u062E\u0635\u0635",
    en: "custom end line, spelled exactly as supplied"
  }];
  var _OUTRO_LAYOUTS = [{
    id: "center",
    ar: "\u062F\u0639\u0648\u0629 \u0648\u0633\u0637",
    en: "centered CTA under the logo"
  }, {
    id: "split",
    ar: "\u0634\u0627\u0634\u0629 \u0645\u0646\u0642\u0633\u0645\u0629",
    en: "split-screen end card: mark one side, CTA the other, both title-safe"
  }, {
    id: "logo_socials",
    ar: "\u0634\u0639\u0627\u0631 + \u062D\u0633\u0627\u0628\u0627\u062A",
    en: "logo plus only the social handles the user supplied \u2014 never invent platforms"
  }, {
    id: "video_end",
    ar: "\u0643\u0631\u062A \u0646\u0647\u0627\u064A\u0629 \u0641\u064A\u062F\u064A\u0648",
    en: "video end card grammar, platform-safe"
  }, {
    id: "product_end",
    ar: "\u0643\u0631\u062A \u0645\u0646\u062A\u062C",
    en: "product end-card with logo and CTA, still an ident not a commercial"
  }, {
    id: "corporate_end",
    ar: "\u0643\u0631\u062A \u0634\u0631\u0643\u0627\u062A",
    en: "corporate end card, generous title-safe, no subscribe sticker"
  }, {
    id: "minimal_end",
    ar: "\u0643\u0631\u062A \u0628\u0633\u064A\u0637",
    en: "minimal end card: mark, one line, hold"
  }];
  var _COLOR_PALETTES = [{
    id: "copper",
    ar: "\u0646\u062D\u0627\u0633 \u0627\u0644\u0627\u0633\u062A\u0648\u062F\u064A\u0648",
    primary: "#d4a574",
    secondary: "#e8b86d",
    accent: "#c45c4a",
    bgColor: "#0b0c10",
    textColor: "#f4efe6"
  }, {
    id: "ink_gold",
    ar: "\u0630\u0647\u0628 \u0644\u064A\u0644\u064A",
    primary: "#c9a227",
    secondary: "#f4efe6",
    accent: "#d4a574",
    bgColor: "#08090c",
    textColor: "#f4efe6"
  }, {
    id: "teal",
    ar: "\u062A\u0631\u0643\u0648\u0627\u0632",
    primary: "#7dd3c7",
    secondary: "#d4a574",
    accent: "#e8b86d",
    bgColor: "#071014",
    textColor: "#e8f6f4"
  }, {
    id: "broadcast",
    ar: "\u0628\u062B",
    primary: "#c45c4a",
    secondary: "#f4efe6",
    accent: "#e8b86d",
    bgColor: "#0c0b0b",
    textColor: "#f4efe6"
  }, {
    id: "pitch",
    ar: "\u0645\u0644\u0639\u0628",
    primary: "#b8e05a",
    secondary: "#f4efe6",
    accent: "#7dd3c7",
    bgColor: "#0a0c08",
    textColor: "#f4efe6"
  }, {
    id: "royal",
    ar: "\u0645\u0644\u0643\u064A",
    primary: "#8b7cf6",
    secondary: "#e8b86d",
    accent: "#d4a574",
    bgColor: "#0c0b12",
    textColor: "#f0eefc"
  }];
  function tmpl(id, name, nameEn, hint, motionLevel, motionLevelAr, category, categoryAr, gradient, defaults, audioHint) {
    return {
      id: id,
      name: name,
      nameEn: nameEn,
      hint: hint,
      motionLevel: motionLevel,
      motionLevelAr: motionLevelAr,
      category: category,
      categoryAr: categoryAr,
      gradient: gradient,
      defaults: defaults,
      audioHint: audioHint
    };
  }
  var _STYLE_TEMPLATES = [tmpl("luxury", "\u0641\u0627\u062E\u0631", "Luxury", "\u0643\u0634\u0641 \u0631\u0632\u064A\u0646\u060C \u0645\u0639\u062F\u0646 \u0648\u0630\u0647\u0628\u060C \u0636\u0648\u0621 \u062D\u062C\u0645\u064A", "subtle", "\u0647\u0627\u062F\u0626", "luxe", "\u0641\u0627\u062E\u0631", ["#2a1c10", "#d4a574"], {
    motion: "light_sweep",
    intensity: "subtle",
    camera: "slow_push",
    lighting: "golden",
    bgStyle: "dark",
    logoBehavior: "light_sweep",
    textAnim: "fade"
  }, "restrained luxury whoosh and a soft golden impact, no melody that sings, no vocals"), tmpl("tech", "\u062A\u0642\u0646\u064A", "Tech", "\u062A\u062C\u0645\u064A\u0639 \u0647\u0646\u062F\u0633\u064A\u060C \u0634\u0628\u0643\u0629 \u0636\u0648\u0621 \u0646\u0638\u064A\u0641\u0629", "balanced", "\u0645\u062A\u0648\u0627\u0632\u0646", "energy", "\u0637\u0627\u0642\u0629", ["#0b1c1c", "#7dd3c7"], {
    motion: "assemble",
    intensity: "balanced",
    camera: "orbit",
    lighting: "neon",
    bgStyle: "particles",
    logoBehavior: "scale_in",
    textAnim: "tracking"
  }, "clean digital tick and a short precision hit, no speech"), tmpl("news", "\u0625\u062E\u0628\u0627\u0631\u064A", "News", "\u0628\u062B \u0648\u0627\u062B\u0642\u060C \u062D\u0648\u0627\u0641 \u062D\u0627\u062F\u0629\u060C \u062B\u0628\u0627\u062A \u0633\u0631\u064A\u0639", "balanced", "\u0645\u062A\u0648\u0627\u0632\u0646", "broadcast", "\u0628\u062B", ["#1a1010", "#c45c4a"], {
    motion: "camera_push",
    intensity: "balanced",
    camera: "static",
    lighting: "dramatic",
    bgStyle: "solid",
    logoBehavior: "center_hold",
    textAnim: "slide"
  }, "broadcast stinger, short and authoritative, no dialogue"), tmpl("kids", "\u0623\u0637\u0641\u0627\u0644", "Kids", "\u0623\u0644\u0648\u0627\u0646 \u062F\u0627\u0641\u0626\u0629\u060C \u062D\u0631\u0643\u0629 \u0645\u0631\u062D\u0629 \u062F\u0648\u0646 \u0641\u0648\u0636\u0649", "dynamic", "\u062F\u064A\u0646\u0627\u0645\u064A\u0643\u064A", "energy", "\u0637\u0627\u0642\u0629", ["#2a1a08", "#e8b86d"], {
    motion: "particle",
    intensity: "dynamic",
    camera: "zoom_in",
    lighting: "soft",
    bgStyle: "gradient",
    logoBehavior: "scale_in",
    textAnim: "slide"
  }, "bright playful chime and a soft bounce, no lyrics, no cartoon voices"), tmpl("cinematic", "\u0633\u064A\u0646\u0645\u0627\u0626\u064A", "Cinematic", "\u0636\u0628\u0627\u0628 \u062D\u062C\u0645\u064A\u060C \u0643\u0634\u0641 \u0628\u0637\u064A\u0621\u060C \u0641\u064A\u0644\u0645", "subtle", "\u0647\u0627\u062F\u0626", "luxe", "\u0641\u0627\u062E\u0631", ["#121018", "#d4a574"], {
    motion: "reveal",
    intensity: "balanced",
    camera: "slow_push",
    lighting: "cinematic",
    bgStyle: "dark",
    logoBehavior: "scale_in",
    textAnim: "fade"
  }, "cinematic low swell and a tasteful impact, no trailer voice-over"), tmpl("minimal", "\u0628\u0633\u064A\u0637", "Minimal", "\u062D\u0631\u0643\u0629 \u0642\u0644\u064A\u0644\u0629\u060C \u0641\u0631\u0627\u063A \u0641\u0627\u062E\u0631\u060C \u0648\u0636\u0648\u062D", "subtle", "\u0647\u0627\u062F\u0626", "luxe", "\u0641\u0627\u062E\u0631", ["#161616", "#f4efe6"], {
    motion: "minimal_fade",
    intensity: "subtle",
    camera: "static",
    lighting: "soft",
    bgStyle: "solid",
    logoBehavior: "center_hold",
    textAnim: "fade"
  }, "almost silent: a single soft tick, then stillness"), tmpl("sport", "\u0631\u064A\u0627\u0636\u064A", "Sport", "\u0637\u0627\u0642\u0629 \u0648\u0627\u062B\u0642\u0629\u060C \u0627\u0642\u062A\u0631\u0627\u0628 \u062D\u0627\u0633\u0645", "dynamic", "\u062F\u064A\u0646\u0627\u0645\u064A\u0643\u064A", "energy", "\u0637\u0627\u0642\u0629", ["#10180c", "#b8e05a"], {
    motion: "camera_push",
    intensity: "dynamic",
    camera: "zoom_in",
    lighting: "dramatic",
    bgStyle: "studio",
    logoBehavior: "scale_in",
    textAnim: "slide"
  }, "athletic hit and a short whoosh, no crowd chant, no commentary"), tmpl("corporate", "\u0634\u0631\u0643\u0627\u062A", "Corporate", "\u0647\u0646\u062F\u0633\u064A\u060C \u0646\u0638\u064A\u0641\u060C \u062B\u0642\u0629 \u0645\u0624\u0633\u0633\u064A\u0629", "balanced", "\u0645\u062A\u0648\u0627\u0632\u0646", "broadcast", "\u0628\u062B", ["#101218", "#d4a574"], {
    motion: "assemble",
    intensity: "balanced",
    camera: "static",
    lighting: "soft",
    bgStyle: "gradient",
    logoBehavior: "center_hold",
    textAnim: "tracking"
  }, "polished corporate ident sting, no speech"), tmpl("gaming", "\u0623\u0644\u0639\u0627\u0628", "Gaming", "\u0637\u0627\u0642\u0629\u060C \u063A\u0644\u064A\u062A\u0634 \u0645\u0646\u0636\u0628\u0637 \u064A\u064F\u062D\u0644 \u0641\u0648\u0631\u0627\u064B", "dynamic", "\u062F\u064A\u0646\u0627\u0645\u064A\u0643\u064A", "energy", "\u0637\u0627\u0642\u0629", ["#140c1c", "#8b7cf6"], {
    motion: "glitch",
    intensity: "dynamic",
    camera: "orbit",
    lighting: "neon",
    bgStyle: "particles",
    logoBehavior: "scale_in",
    textAnim: "tracking"
  }, "short digital glitch-resolve into a clean hit, no voice chat, no lyrics"), tmpl("podcast", "\u0628\u0648\u062F\u0643\u0627\u0633\u062A", "Podcast", "\u062D\u0645\u064A\u0645\u064A\u060C \u0636\u0648\u0621 \u062F\u0627\u0641\u0626\u060C \u062B\u0628\u0627\u062A \u0627\u0644\u0627\u0633\u0645", "balanced", "\u0645\u062A\u0648\u0627\u0632\u0646", "broadcast", "\u0628\u062B", ["#1a140c", "#e8b86d"], {
    motion: "reveal",
    intensity: "balanced",
    camera: "slow_push",
    lighting: "golden",
    bgStyle: "studio",
    logoBehavior: "center_hold",
    textAnim: "fade"
  }, "warm analog whoosh and a soft ident hit, no spoken intro"), tmpl("elegant", "\u0623\u0646\u064A\u0642", "Elegant", "\u062E\u0637\u0648\u0637 \u0631\u0641\u064A\u0639\u0629\u060C \u0643\u0634\u0641 \u0647\u0627\u062F\u0626\u060C \u062A\u0628\u0627\u064A\u0646 \u0646\u0627\u0639\u0645", "subtle", "\u0647\u0627\u062F\u0626", "luxe", "\u0641\u0627\u062E\u0631", ["#1a1612", "#e8d5b5"], {
    motion: "minimal_fade",
    intensity: "subtle",
    camera: "static",
    lighting: "soft",
    bgStyle: "gradient",
    logoBehavior: "center_hold",
    textAnim: "tracking"
  }, "a single crystalline tick, then silence \u2014 no melody, no vocals"), tmpl("documentary", "\u0648\u062B\u0627\u0626\u0642\u064A", "Documentary", "\u0636\u0648\u0621 \u0637\u0628\u064A\u0639\u064A\u060C \u0643\u0634\u0641 \u0628\u0637\u064A\u0621\u060C \u062C\u062F\u064A\u0629 \u0647\u0627\u062F\u0626\u0629", "subtle", "\u0647\u0627\u062F\u0626", "broadcast", "\u0628\u062B", ["#141210", "#c4a574"], {
    motion: "reveal",
    intensity: "subtle",
    camera: "slow_push",
    lighting: "cinematic",
    bgStyle: "dark",
    logoBehavior: "center_hold",
    textAnim: "fade"
  }, "low documentary swell, no narration, no score melody, no vocals"), tmpl("education", "\u062A\u0639\u0644\u064A\u0645\u064A", "Education", "\u0648\u0636\u0648\u062D\u060C \u062B\u0642\u0629 \u0647\u0627\u062F\u0626\u0629\u060C \u0642\u0631\u0627\u0621\u0629 \u0641\u0648\u0631\u064A\u0629", "balanced", "\u0645\u062A\u0648\u0627\u0632\u0646", "learn", "\u062A\u0639\u0644\u064A\u0645", ["#101418", "#7dd3c7"], {
    motion: "assemble",
    intensity: "balanced",
    camera: "static",
    lighting: "soft",
    bgStyle: "solid",
    logoBehavior: "center_hold",
    textAnim: "slide"
  }, "clean educational sting, short and friendly, no lecture voice"), tmpl("futuristic", "\u0645\u0633\u062A\u0642\u0628\u0644\u064A", "Futuristic", "\u062E\u0637\u0648\u0637 \u0636\u0648\u0621\u060C \u0639\u0645\u0642\u060C \u0642\u0641\u0644 \u0647\u0646\u062F\u0633\u064A", "balanced", "\u0645\u062A\u0648\u0627\u0632\u0646", "energy", "\u0637\u0627\u0642\u0629", ["#0a121c", "#7dd3c7"], {
    motion: "energy",
    intensity: "balanced",
    camera: "orbit",
    lighting: "volumetric",
    bgStyle: "tech",
    logoBehavior: "scale_in",
    textAnim: "tracking"
  }, "precise tech ident ticks resolving into a clean hit, no speech"), tmpl("neon", "\u0646\u064A\u0648\u0646", "Neon", "\u0646\u064A\u0648\u0646 \u0645\u0646\u0636\u0628\u0637\u060C \u0644\u064A\u0633 \u062F\u064A\u0633\u0643\u0648", "dynamic", "\u062F\u064A\u0646\u0627\u0645\u064A\u0643\u064A", "energy", "\u0637\u0627\u0642\u0629", ["#12081a", "#c45cff"], {
    motion: "glitch",
    intensity: "dynamic",
    camera: "zoom_in",
    lighting: "neon",
    bgStyle: "dark",
    logoBehavior: "light_sweep",
    textAnim: "tracking"
  }, "short neon hit, no club music, no vocals"), tmpl("metallic", "\u0645\u0639\u062F\u0646\u064A", "Metallic", "\u0645\u0639\u062F\u0646 \u0645\u0635\u0642\u0648\u0644\u060C \u0645\u0633\u062D \u0636\u0648\u0621", "subtle", "\u0647\u0627\u062F\u0626", "luxe", "\u0641\u0627\u062E\u0631", ["#161414", "#c9b8a0"], {
    motion: "light_sweep",
    intensity: "subtle",
    camera: "slow_push",
    lighting: "studio",
    bgStyle: "studio",
    logoBehavior: "light_sweep",
    textAnim: "fade"
  }, "metallic whoosh, no vocals"), tmpl("editorial", "\u062A\u062D\u0631\u064A\u0631\u064A", "Editorial", "\u0637\u0628\u0627\u0639\u0629 \u0648\u0627\u062B\u0642\u0629\u060C \u0643\u0634\u0641 \u0647\u0627\u062F\u0626", "subtle", "\u0647\u0627\u062F\u0626", "broadcast", "\u0628\u062B", ["#141210", "#f4efe6"], {
    motion: "minimal_fade",
    intensity: "subtle",
    camera: "static",
    lighting: "high_contrast",
    bgStyle: "solid",
    logoBehavior: "center_hold",
    textAnim: "tracking"
  }, "a single editorial tick, then silence"), tmpl("fashion", "\u0623\u0632\u064A\u0627\u0621", "Fashion", "\u0623\u0646\u0627\u0642\u0629 \u0628\u0637\u064A\u0626\u0629\u060C \u062A\u0628\u0627\u064A\u0646 \u0646\u0627\u0639\u0645", "subtle", "\u0647\u0627\u062F\u0626", "luxe", "\u0641\u0627\u062E\u0631", ["#1a1014", "#e8d5b5"], {
    motion: "cinematic_reveal",
    intensity: "subtle",
    camera: "slow_push",
    lighting: "soft",
    bgStyle: "gradient",
    logoBehavior: "center_hold",
    textAnim: "fade"
  }, "soft luxury whoosh, no vocals"), tmpl("food", "\u0637\u0639\u0627\u0645", "Food", "\u062F\u0641\u0621\u060C \u0636\u0648\u0621 \u0634\u0647\u0651\u064A\u060C \u062B\u0628\u0627\u062A \u0627\u0644\u0627\u0633\u0645", "balanced", "\u0645\u062A\u0648\u0627\u0632\u0646", "learn", "\u062A\u0639\u0644\u064A\u0645", ["#1c140c", "#e8b86d"], {
    motion: "reveal",
    intensity: "balanced",
    camera: "slow_push",
    lighting: "golden",
    bgStyle: "studio",
    logoBehavior: "scale_in",
    textAnim: "fade"
  }, "warm hospitality sting, no voice-over of a menu"), tmpl("organic", "\u0639\u0636\u0648\u064A", "Organic", "\u062D\u0631\u0643\u0629 \u0633\u0627\u0626\u0644\u0629 \u0647\u0627\u062F\u0626\u0629\u060C \u0637\u0628\u064A\u0639\u0629", "subtle", "\u0647\u0627\u062F\u0626", "luxe", "\u0641\u0627\u062E\u0631", ["#10180c", "#b8e05a"], {
    motion: "liquid",
    intensity: "subtle",
    camera: "static",
    lighting: "soft",
    bgStyle: "nature",
    logoBehavior: "center_hold",
    textAnim: "fade"
  }, "soft natural air, no folk song, no vocals"), tmpl("glass", "\u0632\u062C\u0627\u062C\u064A", "Glass", "\u0632\u062C\u0627\u062C \u0648\u0636\u0648\u0621\u060C \u0627\u0646\u0639\u0643\u0627\u0633 \u062E\u0641\u064A\u0641", "subtle", "\u0647\u0627\u062F\u0626", "luxe", "\u0641\u0627\u062E\u0631", ["#101418", "#cde8f4"], {
    motion: "reveal",
    intensity: "subtle",
    camera: "slow_push",
    lighting: "soft",
    bgStyle: "gradient",
    logoBehavior: "light_sweep",
    textAnim: "fade"
  }, "crystalline tick, then silence"), tmpl("premium", "\u0628\u0631\u064A\u0645\u064A\u0648\u0645", "Premium", "\u0641\u0631\u0627\u063A\u060C \u0645\u0639\u062F\u0646\u060C \u062B\u0642\u0629", "subtle", "\u0647\u0627\u062F\u0626", "luxe", "\u0641\u0627\u062E\u0631", ["#12100c", "#d4a574"], {
    motion: "light_sweep",
    intensity: "subtle",
    camera: "dolly",
    lighting: "golden",
    bgStyle: "dark",
    logoBehavior: "center_hold",
    textAnim: "minimal"
  }, "restrained luxury whoosh, no vocals"), tmpl("clean", "\u0646\u0638\u064A\u0641", "Clean", "\u0623\u0628\u064A\u0636/\u062F\u0627\u0643\u0646 \u0646\u0638\u064A\u0641\u060C \u062D\u0631\u0643\u0629 \u0642\u0644\u064A\u0644\u0629", "subtle", "\u0647\u0627\u062F\u0626", "learn", "\u062A\u0639\u0644\u064A\u0645", ["#0e1014", "#f4efe6"], {
    motion: "minimal_fade",
    intensity: "subtle",
    camera: "static",
    lighting: "minimal",
    bgStyle: "solid",
    logoBehavior: "center_hold",
    textAnim: "fade"
  }, "almost silent: a single soft tick, then stillness"), tmpl("dark", "\u062F\u0627\u0643\u0646", "Dark", "\u0641\u0631\u0627\u063A \u0623\u0633\u0648\u062F\u060C \u0636\u0648\u0621 \u0639\u0644\u0627\u0645\u0629 \u0648\u0627\u062D\u062F", "subtle", "\u0647\u0627\u062F\u0626", "luxe", "\u0641\u0627\u062E\u0631", ["#08080a", "#d4a574"], {
    motion: "cinematic_reveal",
    intensity: "subtle",
    camera: "slow_push",
    lighting: "dramatic",
    bgStyle: "dark",
    logoBehavior: "scale_in",
    textAnim: "fade"
  }, "low cinematic swell, no vocals"), tmpl("energetic", "\u062D\u064A\u0648\u064A", "Energetic", "\u0637\u0627\u0642\u0629 \u0648\u0627\u062B\u0642\u0629 \u062F\u0648\u0646 \u0641\u0648\u0636\u0649", "dynamic", "\u062F\u064A\u0646\u0627\u0645\u064A\u0643\u064A", "energy", "\u0637\u0627\u0642\u0629", ["#1a0c0c", "#e8b86d"], {
    motion: "energy",
    intensity: "dynamic",
    camera: "zoom_in",
    lighting: "high_contrast",
    bgStyle: "particles",
    logoBehavior: "scale_in",
    textAnim: "slide"
  }, "short energy hit and whoosh, no lyrics"), tmpl("realestate", "\u0639\u0642\u0627\u0631\u0627\u062A", "Real Estate", "\u062B\u0642\u0629\u060C \u0636\u0648\u0621 \u062F\u0627\u0641\u0626\u060C \u062B\u0628\u0627\u062A \u0627\u0644\u0627\u0633\u0645", "balanced", "\u0645\u062A\u0648\u0627\u0632\u0646", "broadcast", "\u0628\u062B", ["#14120c", "#d4a574"], {
    motion: "assemble",
    intensity: "balanced",
    camera: "slow_push",
    lighting: "golden",
    bgStyle: "gradient",
    logoBehavior: "center_hold",
    textAnim: "slide"
  }, "polished hospitality sting, no speech"), tmpl("startup", "\u0646\u0627\u0634\u0626\u0629", "Startup", "\u0648\u0636\u0648\u062D\u060C \u0637\u0627\u0642\u0629 \u0645\u062D\u0633\u0648\u0628\u0629", "balanced", "\u0645\u062A\u0648\u0627\u0632\u0646", "energy", "\u0637\u0627\u0642\u0629", ["#0c1018", "#7dd3c7"], {
    motion: "assemble",
    intensity: "balanced",
    camera: "zoom_in",
    lighting: "studio",
    bgStyle: "tech",
    logoBehavior: "scale_in",
    textAnim: "tracking"
  }, "clean digital tick, no speech")];
  var _VARIATIONS = [{
    id: "minimal",
    ar: "\u0628\u0633\u064A\u0637",
    en: "A \u2014 Minimal",
    patch: {
      intensity: "subtle",
      motion: "minimal_fade",
      camera: "static",
      lighting: "minimal",
      bgStyle: "solid"
    }
  }, {
    id: "cinematic",
    ar: "\u0633\u064A\u0646\u0645\u0627\u0626\u064A",
    en: "B \u2014 Cinematic",
    patch: {
      intensity: "balanced",
      lighting: "cinematic",
      camera: "slow_push",
      motion: "cinematic_reveal"
    }
  }, {
    id: "dynamic",
    ar: "\u062F\u064A\u0646\u0627\u0645\u064A\u0643\u064A",
    en: "C \u2014 Dynamic",
    patch: {
      intensity: "dynamic",
      camera: "zoom_in",
      motion: "energy"
    }
  }, {
    id: "premium",
    ar: "\u0628\u0631\u064A\u0645\u064A\u0648\u0645",
    en: "D \u2014 Premium",
    patch: {
      intensity: "subtle",
      lighting: "golden",
      motion: "light_sweep",
      logoBehavior: "light_sweep"
    }
  }];
  var _INDUSTRY_STYLE = {
    tech: "tech",
    media: "cinematic",
    education: "education",
    podcast: "podcast",
    games: "gaming",
    fashion: "fashion",
    food: "food",
    realestate: "realestate",
    corporate: "corporate",
    personal: "minimal",
    channel: "cinematic",
    finance: "corporate",
    healthcare: "clean",
    consulting: "corporate",
    retail: "energetic",
    nonprofit: "elegant",
    university: "education",
    school: "education",
    government: "corporate",
    sports: "sport",
    restaurant: "food",
    event: "cinematic",
    wedding: "elegant"
  };
  function _emptyDraft() {
    return {
      kind: "intro",
      activePiece: "intro",
      duration: 5,
      aspect: "16:9",
      resolution: "720p",
      brandName: "",
      tagline: "",
      description: "",
      industry: "",
      audience: "creator",
      language: "ar",
      logo: null,
      primary: "#d4a574",
      secondary: "#e8b86d",
      bgColor: "#0b0c10",
      styleId: "cinematic",
      motion: "reveal",
      intensity: "balanced",
      camera: "slow_push",
      lighting: "cinematic",
      bgStyle: "dark",
      logoBehavior: "scale_in",
      textAnim: "fade",
      outroCta: "subscribe",
      customCta: "",
      vision: "",
      website: "",
      accent: "#c45c4a",
      textColor: "#f4efe6",
      platform: "",
      projectType: "",
      brandRules: "",
      brandLock: true,
      sound: "cinematic",
      socials: "",
      brandVoice: "cinematic",
      logoPosition: "center",
      logoFinish: "none",
      outroLayout: "center",
      nameScript: "as_typed"
    };
  }
  function _resolveSlot(kind, activePiece) {
    if (kind === "logo") return "logo";
    if (kind === "both") return activePiece;
    return kind;
  }
  function _apiAspect(aspect) {
    return aspect === "16:9" ? "16:9" : "9:16";
  }
  function _stripDataUrl(dataUrl) {
    if (!dataUrl) return void 0;
    var i = dataUrl.indexOf(",");
    return i >= 0 ? dataUrl.slice(i + 1) : dataUrl;
  }
  function _applyTemplate(draft, styleId) {
    var t = _STYLE_TEMPLATES.find(function (s) {
      return s.id === styleId;
    });
    if (!t) return __spreadProps(__spreadValues({}, draft), {
      styleId: styleId
    });
    return __spreadValues(__spreadProps(__spreadValues({}, draft), {
      styleId: styleId
    }), t.defaults);
  }
  var IDENTITY_LOCK_KEYS = ["logo", "primary", "secondary", "accent", "bgColor", "textColor", "brandName", "duration", "aspect", "website", "tagline", "socials"];
  function _applyVariation(draft, variationId) {
    var v = _VARIATIONS.find(function (x) {
      return x.id === variationId;
    });
    if (!v) return draft;
    var patch = __spreadValues({}, v.patch);
    if (draft.brandLock) {
      var _iterator7 = _createForOfIteratorHelper(IDENTITY_LOCK_KEYS),
        _step7;
      try {
        for (_iterator7.s(); !(_step7 = _iterator7.n()).done;) {
          var key = _step7.value;
          delete patch[key];
        }
      } catch (err) {
        _iterator7.e(err);
      } finally {
        _iterator7.f();
      }
    }
    return __spreadValues(__spreadValues({}, draft), patch);
  }
  var SOUND_IDS = ["none", "cinematic", "corporate", "digital", "impact", "whoosh", "minimal", "epic", "luxury", "technology", "ambient"];
  var PLATFORM_IDS = ["youtube", "tiktok", "instagram", "podcast", "corporate", ""];
  var INTENSITY_IDS = ["subtle", "balanced", "dynamic", "extreme"];
  var VOICE_IDS = ["professional", "bold", "elegant", "friendly", "technical", "youthful", "corporate", "cinematic", "minimal"];
  var POS_IDS = ["center", "left", "right", "top", "bottom"];
  var FINISH_IDS = ["none", "glow", "shadow", "reflection"];
  var LAYOUT_IDS = ["center", "split", "logo_socials", "video_end", "product_end", "corporate_end", "minimal_end"];
  var SCRIPT_IDS = ["as_typed", "ar", "en", "bilingual"];
  var ASPECT_IDS = ["16:9", "9:16", "1:1", "4:5"];
  function _loadDraft() {
    try {
      var raw = localStorage.getItem(_MOTION_STORAGE_KEY);
      if (!raw) return _emptyDraft();
      var parsed = JSON.parse(raw);
      var base = _emptyDraft();
      var intensity = INTENSITY_IDS.includes(parsed.intensity) ? parsed.intensity : base.intensity;
      return __spreadProps(__spreadValues(__spreadValues({}, base), parsed), {
        logo: typeof parsed.logo === "string" ? parsed.logo : null,
        brandLock: parsed.brandLock !== false,
        sound: SOUND_IDS.includes(parsed.sound) ? parsed.sound : base.sound,
        platform: PLATFORM_IDS.includes(parsed.platform) ? parsed.platform : base.platform,
        intensity: intensity,
        aspect: ASPECT_IDS.includes(parsed.aspect) ? parsed.aspect : base.aspect,
        accent: _isHex(String(parsed.accent || "")) ? String(parsed.accent) : base.accent,
        textColor: _isHex(String(parsed.textColor || "")) ? String(parsed.textColor) : base.textColor,
        website: typeof parsed.website === "string" ? parsed.website : "",
        brandRules: typeof parsed.brandRules === "string" ? parsed.brandRules : "",
        projectType: typeof parsed.projectType === "string" ? parsed.projectType : "",
        description: typeof parsed.description === "string" ? parsed.description : "",
        socials: typeof parsed.socials === "string" ? parsed.socials : "",
        brandVoice: VOICE_IDS.includes(parsed.brandVoice) ? parsed.brandVoice : base.brandVoice,
        logoPosition: POS_IDS.includes(parsed.logoPosition) ? parsed.logoPosition : base.logoPosition,
        logoFinish: FINISH_IDS.includes(parsed.logoFinish) ? parsed.logoFinish : base.logoFinish,
        outroLayout: LAYOUT_IDS.includes(parsed.outroLayout) ? parsed.outroLayout : base.outroLayout,
        nameScript: SCRIPT_IDS.includes(parsed.nameScript) ? parsed.nameScript : base.nameScript
      });
    } catch (e) {
      return _emptyDraft();
    }
  }
  function _saveDraft(draft) {
    try {
      localStorage.setItem(_MOTION_STORAGE_KEY, JSON.stringify(draft));
    } catch (e) {
      try {
        var _a = draft,
          _logo = _a.logo,
          rest = __objRest(_a, ["logo"]);
        localStorage.setItem(_MOTION_STORAGE_KEY, JSON.stringify(__spreadProps(__spreadValues({}, rest), {
          logo: null
        })));
      } catch (e2) {}
    }
  }
  function _readPromptHandoff() {
    try {
      var raw = sessionStorage.getItem(_PROMPT_HANDOFF_KEY);
      if (!raw) return null;
      var data = JSON.parse(raw);
      var best = String((data == null ? void 0 : data.bestFor) || "").toLowerCase();
      if (!["intro", "outro", "video"].includes(best)) return null;
      sessionStorage.removeItem(_PROMPT_HANDOFF_KEY);
      return data;
    } catch (e) {
      return null;
    }
  }
  function _applyHandoff(draft, handoff) {
    var best = String(handoff.bestFor || "").toLowerCase();
    var next = __spreadValues({}, draft);
    var title = String(handoff.title || "").trim();
    var prompt = String(handoff.prompt || "").trim();
    if (title && !next.brandName.trim()) next.brandName = title.slice(0, 80);
    if (prompt) next.vision = prompt.slice(0, 1200);
    if (best === "intro") {
      next.kind = "intro";
      next.activePiece = "intro";
    } else if (best === "outro") {
      next.kind = "outro";
      next.activePiece = "outro";
    }
    return next;
  }
  function _applyHeroPreset(draft, choice) {
    if (choice === "podcast" || choice === "channel") {
      var preset = _HERO_PRESETS.find(function (p) {
        return p.id === choice;
      });
      if (!preset) return draft;
      var next = __spreadProps(__spreadValues(__spreadValues({}, draft), preset.patch), {
        kind: preset.kind,
        activePiece: preset.kind === "outro" ? "outro" : "intro"
      });
      return _applyTemplate(next, preset.styleId);
    }
    var projectType = choice === "logo" ? "logo_sting" : choice === "outro" ? "youtube_outro" : choice === "both" ? "" : "youtube_intro";
    return __spreadProps(__spreadValues({}, draft), {
      kind: choice,
      activePiece: choice === "outro" ? "outro" : "intro",
      projectType: projectType
    });
  }
  function _slotLabelAr(slot) {
    if (slot === "outro") return "\u0623\u0648\u062A\u0631\u0648";
    if (slot === "logo") return "\u062A\u062D\u0631\u064A\u0643 \u0627\u0644\u0634\u0639\u0627\u0631";
    return "\u0627\u0646\u062A\u0631\u0648";
  }
  function _najeUnderstood(draft, slot) {
    var style = _STYLE_TEMPLATES.find(function (s) {
      return s.id === draft.styleId;
    });
    var motion = _MOTIONS.find(function (m) {
      return m.id === draft.motion;
    });
    var sound = _SOUND_OPTIONS.find(function (s) {
      return s.id === draft.sound;
    });
    var ptype = _PROJECT_TYPES.find(function (p) {
      return p.id === draft.projectType;
    });
    var brand = draft.brandName.trim() || "\u0628\u062F\u0648\u0646 \u0627\u0633\u0645 \u0628\u0639\u062F";
    var parts = [brand, _slotLabelAr(slot), "".concat(draft.duration, "\u062B"), (style == null ? void 0 : style.name) || draft.styleId, (motion == null ? void 0 : motion.ar) || draft.motion, draft.aspect];
    if (ptype) parts.push(ptype.ar);
    if (sound && draft.sound !== "none") parts.push(sound.ar);
    if (draft.brandLock) parts.push("\u0647\u0648\u064A\u0629 \u0645\u0642\u0641\u0648\u0644\u0629");
    return parts.join(" \xB7 ");
  }
  function _motionFilename(brandName, slot, duration, aspect) {
    var raw = (brandName || "Naje").trim() || "Naje";
    var brand = raw.replace(/[<>:"/\\|?*\u0000-\u001f]+/g, "").replace(/\s+/g, "_").slice(0, 48) || "Naje";
    var piece = slot === "outro" ? "Outro" : slot === "logo" ? "Logo" : "Intro";
    var ar = aspect ? "_".concat(aspect.replace(":", "x")) : "";
    return "".concat(brand, "_").concat(piece, "_").concat(duration, "s").concat(ar, ".mp4");
  }
  function pick(list, id) {
    return list.find(function (x) {
      return x.id === id;
    });
  }
  function _computeMotionPlan(draft, slot) {
    var _a, _b, _c;
    var d = draft.duration;
    var motionAr = ((_a = pick(_MOTIONS, draft.motion)) == null ? void 0 : _a.ar) || "\u062D\u0631\u0643\u0629";
    var logoAr = ((_b = pick(_LOGO_BEHAVIORS, draft.logoBehavior)) == null ? void 0 : _b.ar) || "\u0627\u0644\u0634\u0639\u0627\u0631";
    var ctaAr = draft.outroCta === "custom" && draft.customCta.trim() ? draft.customCta.trim() : ((_c = pick(_OUTRO_CTAS, draft.outroCta)) == null ? void 0 : _c.ar) || "\u062F\u0639\u0648\u0629";
    if (slot === "outro") {
      return d === 5 ? [{
        from: 0,
        to: 1.2,
        title: "\u062A\u0647\u062F\u0626\u0629",
        body: "\u0627\u0644\u0643\u0627\u062F\u0631 \u064A\u0635\u0641\u0648 \u0645\u0646 \u0627\u0644\u0645\u062D\u062A\u0648\u0649 \u0646\u062D\u0648 \u0647\u0648\u064A\u0629 \u0627\u0644\u0639\u0644\u0627\u0645\u0629."
      }, {
        from: 1.2,
        to: 3.5,
        title: "\u0627\u0644\u0642\u0641\u0644 + \u0627\u0644\u062F\u0639\u0648\u0629",
        body: "".concat(logoAr, ". \u0627\u0633\u0645 \u0627\u0644\u0639\u0644\u0627\u0645\u0629 \u064A\u0638\u0647\u0631. ").concat(ctaAr, ".")
      }, {
        from: 3.5,
        to: 5,
        title: "\u062B\u0628\u0627\u062A",
        body: "\u0625\u0645\u0633\u0627\u0643 \u0646\u0638\u064A\u0641 \u062C\u0627\u0647\u0632 \u0644\u0644\u0645\u0648\u0646\u062A\u0627\u062C \u0639\u0644\u0649 \u0627\u0644\u0645\u0646\u0635\u0627\u062A."
      }] : [{
        from: 0,
        to: 2.2,
        title: "\u0625\u063A\u0644\u0627\u0642 \u0627\u0644\u0645\u0634\u0647\u062F",
        body: "\u062A\u062E\u0641\u064A\u0641 \u0645\u062D\u0633\u0648\u0628 \u0645\u0646 \u0639\u0627\u0644\u0645 \u0627\u0644\u0645\u062D\u062A\u0648\u0649 \u0625\u0644\u0649 \u0627\u0644\u0639\u0644\u0627\u0645\u0629."
      }, {
        from: 2.2,
        to: 7.2,
        title: "\u0643\u0631\u062A \u0627\u0644\u0646\u0647\u0627\u064A\u0629",
        body: "".concat(logoAr, " \u062B\u0645 \u0627\u0644\u0627\u0633\u0645 \u0648\u0627\u0644\u062F\u0639\u0648\u0629: ").concat(ctaAr, ".")
      }, {
        from: 7.2,
        to: 10,
        title: "\u062B\u0628\u0627\u062A",
        body: "\u0647\u0648\u0627\u0645\u0634 \u0622\u0645\u0646\u0629. \u0627\u0644\u0634\u0639\u0627\u0631 \u062F\u0648\u0646 \u062A\u0634\u0648\u064A\u0647."
      }];
    }
    if (slot === "logo") {
      return d === 5 ? [{
        from: 0,
        to: 1.2,
        title: "\u0643\u0634\u0641 \u0627\u0644\u0634\u0639\u0627\u0631",
        body: "".concat(motionAr, " \u064A\u0628\u062F\u0623 \u0645\u0646 \u0627\u0644\u0641\u0631\u0627\u063A \u0646\u062D\u0648 \u0627\u0644\u0639\u0644\u0627\u0645\u0629.")
      }, {
        from: 1.2,
        to: 3.5,
        title: "\u062A\u062D\u0631\u064A\u0643 \u0627\u0644\u0639\u0644\u0627\u0645\u0629",
        body: "".concat(logoAr, ". \u0627\u0644\u0646\u0633\u0628 \u062B\u0627\u0628\u062A\u0629\u060C \u0628\u0644\u0627 \u062A\u0645\u062F\u062F.")
      }, {
        from: 3.5,
        to: 5,
        title: "\u062B\u0628\u0627\u062A",
        body: "\u0642\u0641\u0644 \u0641\u064A \u0627\u0644\u0648\u0633\u0637. \u0646\u0647\u0627\u064A\u0629 \u0646\u0638\u064A\u0641\u0629."
      }] : [{
        from: 0,
        to: 2.2,
        title: "\u0646\u0641\u0633 \u0627\u0644\u0645\u0627\u062F\u0629",
        body: "\u062C\u0648 \u0627\u0644\u0647\u0648\u064A\u0629 \u0642\u0628\u0644 \u0623\u0646 \u064A\u0643\u062A\u0645\u0644 \u0627\u0644\u0634\u0639\u0627\u0631."
      }, {
        from: 2.2,
        to: 7.2,
        title: "\u0643\u0648\u0631\u064A\u063A\u0631\u0627\u0641\u064A\u0627 \u0627\u0644\u0634\u0639\u0627\u0631",
        body: "".concat(motionAr, " + ").concat(logoAr, ". \u0627\u0644\u0627\u0633\u0645 \u0625\u0646 \u0644\u0632\u0645.")
      }, {
        from: 7.2,
        to: 10,
        title: "\u062B\u0628\u0627\u062A",
        body: "\u0627\u0644\u0639\u0644\u0627\u0645\u0629 \u062A\u064F\u0645\u0633\u064E\u0643 \u062F\u0648\u0646 \u062A\u0634\u0648\u064A\u0647 \u062D\u062A\u0649 \u0646\u0647\u0627\u064A\u0629 \u0627\u0644\u0646\u0627\u0641\u0630\u0629."
      }];
    }
    return d === 5 ? [{
      from: 0,
      to: 1.2,
      title: "\u0643\u0634\u0641 \u0627\u0644\u0634\u0639\u0627\u0631",
      body: "\u0627\u0641\u062A\u062A\u0627\u062D \u0627\u0644\u0645\u0632\u0627\u062C \u062B\u0645 ".concat(motionAr, ".")
    }, {
      from: 1.2,
      to: 3.5,
      title: "\u0627\u0633\u0645 \u0627\u0644\u0639\u0644\u0627\u0645\u0629 + \u062D\u0631\u0643\u0629",
      body: "".concat(logoAr, ". \u0627\u0644\u0627\u0633\u0645 \u064A\u0642\u0631\u0623 \u0628\u0648\u0636\u0648\u062D.")
    }, {
      from: 3.5,
      to: 5,
      title: "\u062B\u0628\u0627\u062A",
      body: "\u0642\u0641\u0644 \u062C\u0627\u0647\u0632 \u0644\u0644\u0642\u0637\u0639 \u0639\u0644\u0649 \u0627\u0644\u0645\u062D\u062A\u0648\u0649."
    }] : [{
      from: 0,
      to: 2.2,
      title: "\u0627\u0641\u062A\u062A\u0627\u062D",
      body: "\u0639\u0627\u0644\u0645 \u0627\u0644\u0639\u0644\u0627\u0645\u0629 \u062F\u0648\u0646 \u0627\u0632\u062F\u062D\u0627\u0645 \u0643\u062A\u0627\u0628\u064A."
    }, {
      from: 2.2,
      to: 7.2,
      title: "\u0627\u0633\u0645 \u0627\u0644\u0639\u0644\u0627\u0645\u0629 + \u062D\u0631\u0643\u0629",
      body: "".concat(motionAr, " \u064A\u062C\u0645\u0639 \u0627\u0644\u0642\u0641\u0644. ").concat(logoAr, ".")
    }, {
      from: 7.2,
      to: 10,
      title: "\u062B\u0628\u0627\u062A",
      body: "\u0625\u0645\u0633\u0627\u0643 \u0641\u0627\u062E\u0631 \u0642\u0628\u0644 \u0623\u0646 \u064A\u0628\u062F\u0623 \u0627\u0644\u0645\u062D\u062A\u0648\u0649."
    }];
  }
  function languageBlock(draft) {
    if (draft.language === "en") {
      return "On-screen type in English only. Spell the brand name and tagline exactly. No garbled letters.";
    }
    if (draft.language === "bilingual") {
      return "Bilingual lockup: Arabic connected RTL plus English tracking-tight. Do not collide the two scripts. If either line cannot be spelled perfectly, omit that line rather than misspell it.";
    }
    return "On-screen type in Arabic, fully connected RTL, correct letterforms. If Arabic cannot be rendered perfectly connected, omit on-screen type and hold the logo only. Never output disconnected Arabic glyphs.";
  }
  function aspectBlock(aspect) {
    if (aspect === "16:9") {
      return "Aspect 16:9 YouTube widescreen. Keep logo and type inside title-safe (inset ~8%).";
    }
    if (aspect === "1:1") {
      return "Delivered frame is 9:16 vertical. Compose a SQUARE-SAFE centered 1:1 lockup inside that 9:16 frame: all logo and type live strictly in the center square. Dark or brand-color fields fill above and below. Nothing essential in the top or bottom 16% of the frame. This is not native 1:1 output.";
    }
    if (aspect === "4:5") {
      return "Delivered frame is 9:16 vertical. Compose a 4:5 Instagram-safe lockup inside that 9:16 frame (centered 4:5 window). Nothing essential in the leftover top/bottom strips. This is not native 4:5 output.";
    }
    return "Aspect 9:16 vertical (Shorts / TikTok). Keep logo and type in the central safe area, away from UI chrome at top and bottom.";
  }
  function inferredPlatform(draft) {
    if (draft.platform) return draft.platform;
    var pt = draft.projectType;
    if (pt === "youtube_intro" || pt === "youtube_outro" || pt === "channel") return "youtube";
    if (pt === "tiktok" || pt === "shorts") return "tiktok";
    if (pt === "instagram" || pt === "reels") return "instagram";
    if (pt === "podcast") return "podcast";
    if (pt === "corporate" || pt === "company_presentation") return "corporate";
    return "";
  }
  function platformBlock(platform) {
    if (platform === "youtube") {
      return "Platform: YouTube. Keep logo and type inside 16:9 title-safe. Leave the lower-right and lower-third clear of essential marks so player UI does not cover the lockup.";
    }
    if (platform === "tiktok") {
      return "Platform: TikTok 9:16. Keep the mark in the central safe area. Nothing essential in the top 12% (username), bottom 18% (captions/buttons), or right 14% (engagement rail).";
    }
    if (platform === "instagram") {
      return "Platform: Instagram Reels. Central 9:16 safe area. Avoid top and bottom UI chrome.";
    }
    if (platform === "podcast") {
      return "Platform: podcast cover / video podcast. Prefer a centered lockup that still reads as a square-ish cover.";
    }
    if (platform === "corporate") {
      return "Platform: corporate / internal / broadcast. Generous title-safe, no social UI chrome, no subscribe sticker.";
    }
    return "";
  }
  function durationBlock(duration, plan) {
    var beats = plan.map(function (b) {
      return "".concat(b.from.toFixed(1), "\u2013").concat(b.to.toFixed(1), "s: ").concat(b.title, " \u2014 ").concat(b.body);
    }).join(" | ");
    if (duration === 5) {
      return "DURATION: The engine generates a 10-second clip. This ident is a 5-SECOND STING. Complete all choreography in 0.0\u20135.0s, then HOLD a clean undistorted logo lockup frozen/still for 5.0\u201310.0s. No new scenes, no extra cuts, no second story after 5s. Do not claim or simulate a native 5-second Omni render. Director beats (sting clock): ".concat(beats, ".");
    }
    return "DURATION: Full 10-second ident. End on a clean logo hold for the last ~2 seconds. Director beats: ".concat(beats, ".");
  }
  function slotNoun(slot) {
    if (slot === "outro") return "OUTRO / end-card broadcast ident";
    if (slot === "logo") return "LOGO STING / brand-mark choreography (not a product commercial)";
    return "INTRO bumper / opening broadcast ident";
  }
  function _composeMotionPrompt(draft, slot) {
    var brand = draft.brandName.trim() || "the brand";
    var style = _STYLE_TEMPLATES.find(function (s) {
      return s.id === draft.styleId;
    });
    var motion = pick(_MOTIONS, draft.motion);
    var intensity = pick(_INTENSITIES, draft.intensity);
    var camera = pick(_CAMERAS, draft.camera);
    var light = pick(_LIGHTS, draft.lighting);
    var backdrop = pick(_BACKDROPS, draft.bgStyle);
    var logoMove = pick(_LOGO_BEHAVIORS, draft.logoBehavior);
    var textAnim = pick(_TEXT_ANIMS, draft.textAnim);
    var cta = pick(_OUTRO_CTAS, draft.outroCta);
    var industry = pick(_INDUSTRIES, draft.industry);
    var audience = pick(_AUDIENCES, draft.audience);
    var voice = pick(_BRAND_VOICES, draft.brandVoice);
    var pos = pick(_LOGO_POSITIONS, draft.logoPosition);
    var finish = pick(_LOGO_FINISHES, draft.logoFinish);
    var layout = pick(_OUTRO_LAYOUTS, draft.outroLayout);
    var ptype = pick(_PROJECT_TYPES, draft.projectType);
    var script = pick(_NAME_SCRIPTS, draft.nameScript);
    var plan = _computeMotionPlan(draft, slot);
    var lines = [];
    lines.push("Create a premium broadcast-quality ".concat(slotNoun(slot), " for \"").concat(brand, "\". This is a channel/company ident, not a live-action product commercial, not UGC, not a talking-head."));
    lines.push(durationBlock(draft.duration, plan));
    lines.push(aspectBlock(draft.aspect));
    var plat = platformBlock(inferredPlatform(draft));
    if (plat) lines.push(plat);
    if (ptype) lines.push("Project type: ".concat(ptype.en, ". Shape pacing and end-card grammar for this use."));
    lines.push("Brand colors locked: primary ".concat(draft.primary, ", secondary ").concat(draft.secondary, ", accent ").concat(draft.accent, ", background ").concat(draft.bgColor, ", text ").concat(draft.textColor, ". Grade every frame to this palette. On-screen type uses ").concat(draft.textColor, ". Accent ").concat(draft.accent, " only as a controlled highlight. No random neon unless lighting is neon."));
    if (script) lines.push("Brand-name lettering: ".concat(script.en, "."));
    if (draft.tagline.trim()) {
      lines.push("On-screen tagline, spelled exactly: \"".concat(draft.tagline.trim(), "\". If it cannot be spelled perfectly, omit the tagline rather than misspell it."));
    } else {
      lines.push("No tagline unless the brand name itself needs a short hold caption.");
    }
    if (draft.description.trim()) {
      lines.push("Brand description (tone only, do not typeset this paragraph): ".concat(draft.description.trim().slice(0, 400)));
    }
    if (draft.website.trim()) {
      lines.push("On-screen website only if it fits the lockup, spelled exactly: \"".concat(draft.website.trim(), "\". Do not invent a different URL. If it cannot be spelled perfectly, omit it rather than misspell it."));
    }
    if (draft.socials.trim()) {
      lines.push("Social handles, ONLY these, spelled exactly, no extra platforms, no invented icons: \"".concat(draft.socials.trim().slice(0, 240), "\". If a handle cannot be spelled perfectly, omit it."));
    } else {
      lines.push("No social icons. Do not invent YouTube / Instagram / TikTok / X marks the user did not supply.");
    }
    lines.push(languageBlock(draft));
    lines.push("Tone: ".concat((style == null ? void 0 : style.nameEn) || "cinematic", " ident (").concat((style == null ? void 0 : style.hint) || "", "). Industry: ").concat((industry == null ? void 0 : industry.ar) || "unspecified", ". Audience: ").concat((audience == null ? void 0 : audience.ar) || "creator", ". Brand voice: ").concat((voice == null ? void 0 : voice.en) || draft.brandVoice, "."));
    lines.push("Motion vocabulary: ".concat((motion == null ? void 0 : motion.en) || draft.motion, ". Intensity: ").concat((intensity == null ? void 0 : intensity.en) || draft.intensity, ". Camera: ").concat((camera == null ? void 0 : camera.en) || draft.camera, ". Lighting: ").concat((light == null ? void 0 : light.en) || draft.lighting, ". Background: ").concat((backdrop == null ? void 0 : backdrop.en) || draft.bgStyle, ". Logo behavior: ").concat((logoMove == null ? void 0 : logoMove.en) || draft.logoBehavior, ". Logo position: ").concat((pos == null ? void 0 : pos.en) || draft.logoPosition, ". Logo finish: ").concat((finish == null ? void 0 : finish.en) || draft.logoFinish, ". Type animation: ").concat((textAnim == null ? void 0 : textAnim.en) || draft.textAnim, "."));
    if (draft.logo) {
      lines.push("A reference logo is attached as the product/logo plate. Preserve the logo identity, proportions, colors, and letterforms EXACTLY. The logo must remain undistorted: no warp, no morph, no redraw, no extra or missing letters, no 3D extrusion that breaks the mark, no reflection that splits the mark. If the engine cannot hold the mark cleanly, prefer a simpler centered hold of the attached logo over a decorative failure.");
    } else {
      lines.push("No logo file. Set the brand name \"".concat(brand, "\" in elegant, perfectly spelled typography as the mark. Never invent a fake pictogram."));
    }
    if (slot === "outro") {
      var custom = draft.outroCta === "custom" ? draft.customCta.trim() : "";
      var site = draft.outroCta === "website" && draft.website.trim() ? " URL lockup spelled exactly: \"".concat(draft.website.trim(), "\".") : "";
      lines.push("OUTRO close: ".concat((cta == null ? void 0 : cta.en) || "clean end-card", ". Layout: ").concat((layout == null ? void 0 : layout.en) || "centered CTA", ".") + (custom ? " Custom line, spelled exactly: \"".concat(custom, "\".") : "") + site + " Platform-safe margins. End on a clean logo hold. No QR code unless the user supplied a URL AND it can be drawn as a tasteful unreadable graphic \u2014 never claim a scannable QR; prefer the spelled URL instead of a fake QR.");
    } else if (slot === "logo") {
      lines.push("The entire piece is logo choreography. Brand name may appear under the mark. No subscribe UI chrome. End on a clean centered logo hold.");
    } else {
      lines.push("INTRO close: end on a clean logo hold with breathing room so an editor can cut to content. No dialogue. No subscribe end-card.");
    }
    var sound = pick(_SOUND_OPTIONS, draft.sound);
    if (draft.sound === "none") {
      lines.push("Audio: silent ident. No music bed, no designed sting, no vocals, no dialogue. Do not invent a separate soundtrack file.");
    } else if (sound) {
      lines.push("Audio (baked into this direction \u2014 not a separate music library or soundtrack file): ".concat(sound.en, ". No dialogue, no lyrics, no presenter, no voice-over."));
    } else if (style == null ? void 0 : style.audioHint) {
      lines.push("Audio (native, design only): ".concat(style.audioHint, ". No dialogue, no lyrics, no presenter, no voice-over."));
    } else {
      lines.push("Audio: short ident whoosh/impact only. No dialogue, no lyrics, no voice-over.");
    }
    if (draft.brandRules.trim()) {
      lines.push("Brand rules (obey; never violate for decoration): ".concat(draft.brandRules.trim().slice(0, 800)));
    }
    if (draft.brandLock) {
      lines.push("Brand lock ON: never invent a new logo, never change the supplied name, never drift the palette, never restyle duration or frame. Hold the given identity.");
    }
    if (draft.vision.trim()) {
      lines.push("Director note from the client (obey unless it contradicts logo integrity or duration): ".concat(draft.vision.trim().slice(0, 1200)));
    }
    lines.push("Hard rules: no dialogue, no garbled typography, no fake UI, no watermark, no extra brand marks, no timeline-editor chrome, no transparent/alpha claims. Broadcast ident. Photoreal lighting on graphic forms is fine; keep it premium and readable. Finish on a still, undistorted logo hold. Opaque MP4 \u2014 never a transparent background.");
    return lines.filter(Boolean).join("\n");
  }
  function rgbToHex(r, g, b) {
    return "#".concat([r, g, b].map(function (x) {
      return Math.max(0, Math.min(255, Math.round(x))).toString(16).padStart(2, "0");
    }).join(""));
  }
  function readPixel(ctx, x, y) {
    var w = ctx.canvas.width;
    var h = ctx.canvas.height;
    var px = Math.max(0, Math.min(w - 1, Math.floor(x)));
    var py = Math.max(0, Math.min(h - 1, Math.floor(y)));
    var d = ctx.getImageData(px, py, 1, 1).data;
    return {
      r: d[0],
      g: d[1],
      b: d[2],
      a: d[3]
    };
  }
  function sat(r, g, b) {
    var max = Math.max(r, g, b);
    var min = Math.min(r, g, b);
    return max === 0 ? 0 : (max - min) / max;
  }
  function luma(r, g, b) {
    return 0.2126 * r + 0.7152 * g + 0.0722 * b;
  }
  function hexToRgb(hex) {
    if (!_isHex(hex)) return null;
    return {
      r: parseInt(hex.slice(1, 3), 16),
      g: parseInt(hex.slice(3, 5), 16),
      b: parseInt(hex.slice(5, 7), 16)
    };
  }
  function hexToHsl(hex) {
    var rgb = hexToRgb(hex);
    if (!rgb) return null;
    var r = rgb.r / 255;
    var g = rgb.g / 255;
    var b = rgb.b / 255;
    var max = Math.max(r, g, b);
    var min = Math.min(r, g, b);
    var l = (max + min) / 2;
    if (max === min) return {
      h: 0,
      s: 0,
      l: l * 100
    };
    var d = max - min;
    var s = l > 0.5 ? d / (2 - max - min) : d / (max + min);
    var h = 0;
    if (max === r) h = ((g - b) / d + (g < b ? 6 : 0)) / 6;else if (max === g) h = ((b - r) / d + 2) / 6;else h = ((r - g) / d + 4) / 6;
    return {
      h: h * 360,
      s: s * 100,
      l: l * 100
    };
  }
  function hslToHex(h, s, l) {
    var ss = Math.max(0, Math.min(100, s)) / 100;
    var ll = Math.max(0, Math.min(100, l)) / 100;
    var hh = (h % 360 + 360) % 360;
    var c = (1 - Math.abs(2 * ll - 1)) * ss;
    var x = c * (1 - Math.abs(hh / 60 % 2 - 1));
    var m = ll - c / 2;
    var r = 0;
    var g = 0;
    var b = 0;
    if (hh < 60) {
      r = c;
      g = x;
    } else if (hh < 120) {
      r = x;
      g = c;
    } else if (hh < 180) {
      g = c;
      b = x;
    } else if (hh < 240) {
      g = x;
      b = c;
    } else if (hh < 300) {
      r = x;
      b = c;
    } else {
      r = c;
      b = x;
    }
    return rgbToHex((r + m) * 255, (g + m) * 255, (b + m) * 255);
  }
  function _generatePaletteFromPrimary(primary) {
    var hsl = hexToHsl(primary) || {
      h: 32,
      s: 55,
      l: 64
    };
    return {
      primary: _isHex(primary) ? primary : "#d4a574",
      secondary: hslToHex((hsl.h + 28) % 360, Math.min(78, hsl.s + 6), Math.min(78, hsl.l + 14)),
      accent: hslToHex((hsl.h + 168) % 360, Math.min(70, hsl.s + 4), Math.max(38, hsl.l - 10)),
      bgColor: hslToHex(hsl.h, Math.min(28, hsl.s * 0.45), 5),
      textColor: "#f4efe6"
    };
  }
  function _contrastWarn(a, b) {
    var aa = hexToRgb(a);
    var bb = hexToRgb(b);
    if (!aa || !bb) return false;
    return Math.abs(luma(aa.r, aa.g, aa.b) - luma(bb.r, bb.g, bb.b)) < 48;
  }
  function _sampleLogoPalette(dataUrl) {
    return new Promise(function (resolve, reject) {
      var img = new Image();
      img.onload = function () {
        try {
          var canvas = document.createElement("canvas");
          var maxSide = 96;
          var iw = img.naturalWidth || img.width || 1;
          var ih = img.naturalHeight || img.height || 1;
          var scale = Math.min(1, maxSide / Math.max(iw, ih));
          canvas.width = Math.max(8, Math.round(iw * scale));
          canvas.height = Math.max(8, Math.round(ih * scale));
          var ctx = canvas.getContext("2d", {
            willReadFrequently: true
          });
          if (!ctx) {
            reject(new Error("canvas"));
            return;
          }
          ctx.drawImage(img, 0, 0, canvas.width, canvas.height);
          var w = canvas.width;
          var h = canvas.height;
          var cx = (w - 1) / 2;
          var cy = (h - 1) / 2;
          var corners = [[0, 0], [w - 1, 0], [0, h - 1], [w - 1, h - 1]];
          var samples = [];
          for (var _i = 0, _corners = corners; _i < _corners.length; _i++) {
            var _corners$_i = _slicedToArray(_corners[_i], 2),
              x = _corners$_i[0],
              y = _corners$_i[1];
            var p = readPixel(ctx, x, y);
            if (!p || p.a < 40) {
              p = readPixel(ctx, x + (cx - x) * 0.22, y + (cy - y) * 0.22);
            }
            if (p && p.a >= 40) samples.push({
              r: p.r,
              g: p.g,
              b: p.b
            });
          }
          var center = readPixel(ctx, cx, cy);
          if (center && center.a >= 40) samples.push({
            r: center.r,
            g: center.g,
            b: center.b
          });
          if (!samples.length) {
            reject(new Error("empty"));
            return;
          }
          var bySat = [].concat(samples).sort(function (a, b) {
            return sat(b.r, b.g, b.b) - sat(a.r, a.g, a.b);
          });
          var byLuma = [].concat(samples).sort(function (a, b) {
            return luma(a.r, a.g, a.b) - luma(b.r, b.g, b.b);
          });
          var primary = bySat[0];
          var secondary = bySat[1] || byLuma[byLuma.length - 1] || primary;
          var accent = bySat[2] || bySat[1] || primary;
          var bg = byLuma[0];
          var light = byLuma[byLuma.length - 1] || primary;
          var text = luma(light.r, light.g, light.b) < 140 ? luma(bg.r, bg.g, bg.b) < 80 ? {
            r: 244,
            g: 239,
            b: 230
          } : {
            r: 11,
            g: 12,
            b: 16
          } : light;
          resolve({
            primary: rgbToHex(primary.r, primary.g, primary.b),
            secondary: rgbToHex(secondary.r, secondary.g, secondary.b),
            accent: rgbToHex(accent.r, accent.g, accent.b),
            bgColor: rgbToHex(bg.r, bg.g, bg.b),
            textColor: rgbToHex(text.r, text.g, text.b)
          });
        } catch (e) {
          reject(e);
        }
      };
      img.onerror = function () {
        return reject(new Error("image"));
      };
      img.src = dataUrl;
    });
  }
  function _rasterizeLogo(dataUrl) {
    return new Promise(function (resolve, reject) {
      var img = new Image();
      img.onload = function () {
        try {
          var canvas = document.createElement("canvas");
          var iw = img.naturalWidth || img.width || 512;
          var ih = img.naturalHeight || img.height || 512;
          var maxSide = 1024;
          var scale = Math.min(1, maxSide / Math.max(iw, ih));
          canvas.width = Math.max(32, Math.round(iw * scale));
          canvas.height = Math.max(32, Math.round(ih * scale));
          var ctx = canvas.getContext("2d");
          if (!ctx) {
            reject(new Error("canvas"));
            return;
          }
          ctx.drawImage(img, 0, 0, canvas.width, canvas.height);
          resolve(canvas.toDataURL("image/png"));
        } catch (e) {
          reject(e);
        }
      };
      img.onerror = function () {
        return reject(new Error("image"));
      };
      img.src = dataUrl;
    });
  }
  function _isHex(v) {
    return /^#[0-9a-fA-F]{6}$/.test(v);
  }
  function _autoBrandPatch(draft) {
    var styleId = draft.industry && _INDUSTRY_STYLE[draft.industry] || draft.styleId || "cinematic";
    var t = _STYLE_TEMPLATES.find(function (s) {
      return s.id === styleId;
    });
    var voice = draft.industry === "games" || draft.industry === "sports" ? "bold" : draft.industry === "corporate" || draft.industry === "finance" || draft.industry === "government" ? "corporate" : draft.industry === "podcast" ? "friendly" : draft.industry === "fashion" || draft.industry === "wedding" ? "elegant" : draft.industry === "tech" ? "technical" : "cinematic";
    var sound = (t == null ? void 0 : t.id) === "minimal" || (t == null ? void 0 : t.id) === "clean" ? "minimal" : (t == null ? void 0 : t.id) === "gaming" || (t == null ? void 0 : t.id) === "sport" || (t == null ? void 0 : t.id) === "energetic" ? "impact" : (t == null ? void 0 : t.id) === "tech" || (t == null ? void 0 : t.id) === "futuristic" || (t == null ? void 0 : t.id) === "startup" ? "technology" : (t == null ? void 0 : t.id) === "luxury" || (t == null ? void 0 : t.id) === "premium" || (t == null ? void 0 : t.id) === "fashion" ? "luxury" : (t == null ? void 0 : t.id) === "corporate" || (t == null ? void 0 : t.id) === "news" ? "corporate" : "cinematic";
    return __spreadProps(__spreadValues({
      styleId: styleId
    }, (t == null ? void 0 : t.defaults) || {}), {
      brandVoice: voice,
      sound: sound
    });
  }
  function _surpriseDirection(draft) {
    var pool = _STYLE_TEMPLATES;
    var t = pool[Math.floor(Math.random() * pool.length)];
    var next = _applyTemplate(draft, t.id);
    var motions = _MOTIONS.map(function (m) {
      return m.id;
    });
    var cameras = _CAMERAS.map(function (c) {
      return c.id;
    });
    next = __spreadProps(__spreadValues({}, next), {
      motion: motions[Math.floor(Math.random() * motions.length)],
      camera: cameras[Math.floor(Math.random() * cameras.length)],
      intensity: t.motionLevel === "subtle" ? "subtle" : t.motionLevel === "dynamic" ? "dynamic" : "balanced"
    });
    if (draft.brandLock) {
      var locked = {};
      var _iterator8 = _createForOfIteratorHelper(IDENTITY_LOCK_KEYS),
        _step8;
      try {
        for (_iterator8.s(); !(_step8 = _iterator8.n()).done;) {
          var key = _step8.value;
          locked[key] = draft[key];
        }
      } catch (err) {
        _iterator8.e(err);
      } finally {
        _iterator8.f();
      }
      next = __spreadValues(__spreadValues({}, next), locked);
    }
    return next;
  }
  function _draftPracticeHints(draft, slot) {
    var hints = [];
    var lines = [draft.brandName, draft.tagline, draft.website, draft.customCta, draft.socials].map(function (s) {
      return s.trim();
    }).filter(Boolean);
    if (draft.duration === 5 && (draft.tagline.trim().length > 36 || lines.length >= 4)) {
      hints.push({
        id: "too_much_text",
        ar: "\u0646\u0635 \u0643\u062B\u064A\u0631 \u0644\u0645\u062F\u0629 5 \u062B\u0648\u0627\u0646\u064D \u2014 \u0642\u062F \u0644\u0627 \u064A\u064F\u0642\u0631\u0623. \u0627\u062E\u062A\u0635\u0631 \u0627\u0644\u0634\u0639\u0627\u0631 \u0627\u0644\u0646\u0635\u064A \u0623\u0648 \u0623\u062E\u0641\u0650 \u0627\u0644\u0645\u0648\u0642\u0639 \u0645\u0646 \u0627\u0644\u0634\u0627\u0634\u0629.",
        level: "warn"
      });
    }
    if (draft.tagline.trim().length > 64) {
      hints.push({
        id: "long_tagline",
        ar: "\u0627\u0644\u0634\u0639\u0627\u0631 \u0627\u0644\u0646\u0635\u064A \u0637\u0648\u064A\u0644 \u0648\u0642\u062F \u064A\u0635\u0639\u0628 \u0642\u0631\u0627\u0621\u062A\u0647 \u0639\u0644\u0649 \u0627\u0644\u0634\u0627\u0634\u0629.",
        level: "warn"
      });
    }
    if (draft.duration === 5 && draft.intensity === "subtle" && (draft.motion === "reveal" || draft.motion === "cinematic_reveal" || draft.motion === "minimal_fade")) {
      hints.push({
        id: "slow_5s",
        ar: "\u062E\u0645\u0633 \u062B\u0648\u0627\u0646\u064D \u0645\u0639 \u0643\u0634\u0641 \u0628\u0637\u064A\u0621 \u0642\u062F \u062A\u064F\u0634\u0639\u0631 \u0628\u0627\u0644\u0628\u0637\u0621. \u0632\u062F \u0627\u0644\u0634\u062F\u0629 \u0623\u0648 \u0627\u062E\u062A\u0635\u0631 \u0627\u0644\u062D\u0631\u0643\u0629.",
        level: "note"
      });
    }
    if (draft.intensity === "extreme" && draft.logoBehavior !== "center_hold") {
      hints.push({
        id: "logo_small",
        ar: "\u062D\u0631\u0643\u0629 \u0639\u0646\u064A\u0641\u0629 \u0642\u062F \u062A\u064F\u0635\u063A\u0651\u0631 \u0627\u0644\u0634\u0639\u0627\u0631. \u062B\u0628\u0627\u062A \u0641\u064A \u0627\u0644\u0648\u0633\u0637 \u0623\u0648\u0636\u062D \u0644\u0644\u0647\u0648\u064A\u0629.",
        level: "warn"
      });
    }
    if (draft.intensity === "extreme" && (draft.motion === "glitch" || draft.bgStyle === "particles")) {
      hints.push({
        id: "fx_heavy",
        ar: "\u0645\u0624\u062B\u0631\u0627\u062A \u0643\u062B\u064A\u0641\u0629 \u0645\u0639 \u0634\u062F\u0629 \u0642\u0635\u0648\u0649 \u0642\u062F \u062A\u064F\u0636\u0639\u0641 \u0648\u0636\u0648\u062D \u0627\u0644\u0639\u0644\u0627\u0645\u0629.",
        level: "warn"
      });
    }
    if (_contrastWarn(draft.primary, draft.bgColor) || _contrastWarn(draft.textColor, draft.bgColor)) {
      hints.push({
        id: "contrast",
        ar: "\u062A\u0628\u0627\u064A\u0646 \u0627\u0644\u0623\u0644\u0648\u0627\u0646 \u0636\u0639\u064A\u0641 \u0628\u064A\u0646 \u0627\u0644\u0646\u0635/\u0627\u0644\u0623\u0633\u0627\u0633\u064A \u0648\u0627\u0644\u062E\u0644\u0641\u064A\u0629 \u2014 \u0642\u062F \u064A\u0635\u0639\u0628 \u0627\u0644\u0642\u0631\u0627\u0621\u0629.",
        level: "warn"
      });
    }
    if (slot === "outro" && draft.outroCta === "website" && !draft.website.trim()) {
      hints.push({
        id: "cta_url",
        ar: "\u062F\u0639\u0648\u0629 \u0627\u0644\u0645\u0648\u0642\u0639 \u0628\u0644\u0627 \u0631\u0627\u0628\u0637 \u2014 \u0623\u0636\u0641 \u0627\u0644\u0645\u0648\u0642\u0639 \u0623\u0648 \u063A\u064A\u0651\u0631 \u0627\u0644\u062F\u0639\u0648\u0629.",
        level: "warn"
      });
    }
    if (slot === "outro" && draft.outroCta === "custom" && !draft.customCta.trim()) {
      hints.push({
        id: "custom_empty",
        ar: "\u062F\u0639\u0648\u0629 \u0645\u062E\u0635\u0635\u0629 \u0641\u0627\u0631\u063A\u0629.",
        level: "warn"
      });
    }
    if (slot === "outro" && draft.outroLayout === "logo_socials" && !draft.socials.trim()) {
      hints.push({
        id: "no_socials",
        ar: "\u062A\u062E\u0637\u064A\u0637 \u0634\u0639\u0627\u0631 + \u062D\u0633\u0627\u0628\u0627\u062A \u062F\u0648\u0646 \u062D\u0633\u0627\u0628\u0627\u062A \u0645\u0643\u062A\u0648\u0628\u0629 \u2014 \u0644\u0646 \u0646\u062E\u062A\u0644\u0642 \u0623\u064A\u0642\u0648\u0646\u0627\u062A.",
        level: "note"
      });
    }
    if (!draft.logo && !draft.brandName.trim()) {
      hints.push({
        id: "no_mark",
        ar: "\u0644\u0627 \u0634\u0639\u0627\u0631 \u0648\u0644\u0627 \u0627\u0633\u0645 \u0628\u0639\u062F \u2014 \u0627\u0643\u062A\u0628 \u0627\u0644\u0627\u0633\u0645 \u0639\u0644\u0649 \u0627\u0644\u0623\u0642\u0644.",
        level: "warn"
      });
    }
    return hints;
  }
  function _designExplanation(draft, slot) {
    var motion = pick(_MOTIONS, draft.motion);
    var intensity = pick(_INTENSITIES, draft.intensity);
    var light = pick(_LIGHTS, draft.lighting);
    var hold = draft.duration === 5 ? "\u062B\u0628\u0627\u062A \u0627\u0644\u0634\u0639\u0627\u0631 \u0641\u064A \u0627\u0644\u062B\u0648\u0627\u0646\u064A 5\u201310 \u062F\u0627\u062E\u0644 \u0646\u0627\u0641\u0630\u0629 \u0627\u0644\u0645\u062D\u0631\u0643" : "\u062B\u0628\u0627\u062A \u0623\u062E\u064A\u0631 \u0644\u0646\u062D\u0648 \u062B\u0627\u0646\u064A\u062A\u064A\u0646";
    return "\u0627\u062E\u062A\u0631\u062A \xAB".concat((motion == null ? void 0 : motion.ar) || draft.motion, "\xBB \u0644\u0623\u0646\u0647\u0627 \u062A\u0646\u0627\u0633\u0628 ").concat(_slotLabelAr(slot), " \u0644\u0645\u062F\u0629 ").concat(draft.duration, " \u062B\u0648\u0627\u0646\u064D \u0648\u062A\u062D\u0627\u0641\u0638 \u0639\u0644\u0649 \u0648\u0636\u0648\u062D \u0627\u0644\u0634\u0639\u0627\u0631. \u0627\u0644\u0634\u062F\u0629 \xAB").concat((intensity == null ? void 0 : intensity.ar) || draft.intensity, "\xBB \u2014 \u0644\u064A\u0633\u062A \u0627\u0644\u0642\u0635\u0648\u0649 \u0627\u0641\u062A\u0631\u0627\u0636\u064A\u0627\u064B. \u0627\u0644\u0625\u0636\u0627\u0621\u0629 \xAB").concat((light == null ? void 0 : light.ar) || draft.lighting, "\xBB. ").concat(hold, ".");
  }
  var _DIRECTOR_STEPS = [{
    at: 0,
    ar: "\u0642\u0631\u0627\u0621\u0629 \u0627\u0644\u0647\u0648\u064A\u0629"
  }, {
    at: 20,
    ar: "\u0628\u0646\u0627\u0621 \u0645\u0641\u0647\u0648\u0645 \u0627\u0644\u062D\u0631\u0643\u0629"
  }, {
    at: 40,
    ar: "\u062A\u0635\u0645\u064A\u0645 \u0627\u0644\u0643\u0634\u0641"
  }, {
    at: 60,
    ar: "\u062A\u0648\u0642\u064A\u062A \u0627\u0644\u0636\u0631\u0628\u0627\u062A"
  }, {
    at: 80,
    ar: "\u062A\u062C\u0647\u064A\u0632 \u0627\u0644\u0625\u062E\u0631\u0627\u062C"
  }];
  function _directorStepForProgress(progress) {
    var label = _DIRECTOR_STEPS[0].ar;
    var _iterator9 = _createForOfIteratorHelper(_DIRECTOR_STEPS),
      _step9;
    try {
      for (_iterator9.s(); !(_step9 = _iterator9.n()).done;) {
        var s = _step9.value;
        if (progress >= s.at) label = s.ar;
      }
    } catch (err) {
      _iterator9.e(err);
    } finally {
      _iterator9.f();
    }
    return label;
  }
  return __toCommonJS(entry_exports);
}();
