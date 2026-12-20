package xyz.zlatanov.frakkintoasters.state.board;

// The New Caprica phase (rule 14): the occupation while Galactica is away, Galactica in orbit after its return (rule
// 14.5), and gone once the Admiral ordered it to leave (rule 14.6).
public enum NewCapricaStep {
    OCCUPIED,
    GALACTICA_IN_ORBIT,
    LEFT
}
